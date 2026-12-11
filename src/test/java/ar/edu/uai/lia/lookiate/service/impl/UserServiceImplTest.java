package ar.edu.uai.lia.lookiate.service.impl;

import ar.edu.uai.lia.lookiate.model.SubscriptionType;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void registerUserSetsCreatedAtAndActivatesUser() {
        User user = new User();
        user.setUserId("u1");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User registered = userService.registerUser(user);

        assertThat(registered.getCreatedAt()).isNotNull();
        assertThat(registered.getIsActive()).isTrue();
        verify(userRepository).save(user);
    }

    @Test
    void updateProfileChangesUserName() {
        User user = new User();
        user.setUserId("u1");
        user.setUserName("viejo");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.updateProfile("u1", " nuevo ", " Córdoba ");

        assertThat(user.getUserName()).isEqualTo("nuevo");
        assertThat(user.getUserLocation()).isEqualTo("Córdoba");
        verify(userRepository).save(user);
    }

    @Test
    void updateProfileThrowsWhenUserNotFound() {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateProfile("missing", "nuevo", null))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void deactivateUserSetsInactive() {
        User user = new User();
        user.setUserId("u1");
        user.setIsActive(true);
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.deactivateUser("u1");

        assertThat(user.getIsActive()).isFalse();
        assertThat(user.isActive()).isFalse();
        verify(userRepository).save(user);
    }

    @Test
    void getUserDetailsReturnsUser() {
        User user = new User();
        user.setUserId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        assertThat(userService.getUserDetails("u1")).isEqualTo(user);
    }

    @Test
    void getUserDetailsThrowsWhenUserNotFound() {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserDetails("missing"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void updateSubscriptionChangesType() {
        User user = new User();
        user.setUserId("u1");
        user.setSubscriptionType("FREE");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.updateSubscription("u1", "PREMIUM");

        assertThat(user.getSubscriptionType()).isEqualTo("PREMIUM");
        verify(userRepository).save(user);
    }

    @Test
    void registerUserDefaultsToFreeSubscription() {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User registered = userService.registerUser(new User());

        assertThat(registered.getSubscriptionType()).isEqualTo("FREE");
        assertThat(registered.plan()).isEqualTo(SubscriptionType.FREE);
    }

    @Test
    void updateSubscriptionNormalizesCase() {
        User user = new User();
        user.setUserId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        userService.updateSubscription("u1", "premium");

        assertThat(user.getSubscriptionType()).isEqualTo("PREMIUM");
    }

    @Test
    void updateSubscriptionRejectsUnknownType() {
        assertThatThrownBy(() -> userService.updateSubscription("u1", "GOLD"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("FREE, PREMIUM");
        verify(userRepository, never()).save(any(User.class));
    }
}
