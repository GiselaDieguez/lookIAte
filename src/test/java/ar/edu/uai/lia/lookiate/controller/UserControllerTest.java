package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.service.UserService;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.dto.UpdateProfileRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private AccessGuard accessGuard;

    private UserController userController;

    @BeforeEach
    void setUp() {
        userController = new UserController(userService, accessGuard, false);
    }

    @Test
    void updateProfileReturnsNoContent() {
        ResponseEntity<Void> response = userController.updateProfile("u1", new UpdateProfileRequest("nuevo", "Rosario"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(accessGuard).requireSelf("u1");
        verify(userService).updateProfile("u1", "nuevo", "Rosario");
    }

    @Test
    void otherUserProfileIsForbidden() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(accessGuard).requireSelf("u2");

        assertThatThrownBy(() -> userController.getDetails("u2"))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(userService);
    }

    @Test
    void deactivateReturnsNoContent() {
        ResponseEntity<Void> response = userController.deactivate("u1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).deactivateUser("u1");
    }

    @Test
    void getDetailsReturnsUser() {
        User user = new User();
        user.setUserId("u1");
        when(userService.getUserDetails("u1")).thenReturn(user);

        ResponseEntity<User> response = userController.getDetails("u1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(user);
    }

    @Test
    void premiumWithoutPaymentsIsForbidden() {
        assertThatThrownBy(() -> userController.updateSubscription("u1", "PREMIUM"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("pagos");
        verifyNoInteractions(userService);
    }

    @Test
    void goingBackToFreeIsAlwaysAllowed() {
        ResponseEntity<Void> response = userController.updateSubscription("u1", "free");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).updateSubscription("u1", "free");
    }

    @Test
    void premiumSelfServiceForTheLocalDemo() {
        UserController demo = new UserController(userService, accessGuard, true);

        ResponseEntity<Void> response = demo.updateSubscription("u1", "PREMIUM");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).updateSubscription("u1", "PREMIUM");
    }
}
