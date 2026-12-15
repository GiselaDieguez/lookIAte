package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.model.Wardrobe;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import ar.edu.uai.lia.lookiate.security.dto.AuthResponse;
import ar.edu.uai.lia.lookiate.security.dto.LoginRequest;
import ar.edu.uai.lia.lookiate.security.dto.RegisterRequest;
import ar.edu.uai.lia.lookiate.security.permission.PermissionService;
import ar.edu.uai.lia.lookiate.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private WardrobeRepository wardrobeRepository;
    @Mock
    private UserService userService;
    @Mock(strictness = Mock.Strictness.LENIENT)
    private PermissionService permissionService;
    @Mock(strictness = Mock.Strictness.LENIENT)
    private ar.edu.uai.lia.lookiate.audit.BitacoraService bitacora;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtService jwtService =
            new JwtService(new JwtProperties("clave-de-prueba-solo-para-tests-0123456789", 60));
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, wardrobeRepository, userService, encoder, jwtService,
                permissionService, bitacora);
        when(permissionService.clientProfile()).thenReturn(
                new ar.edu.uai.lia.lookiate.model.PermissionGroup("grupo-cliente", "Cliente", null, true));
    }

    private User existing(String password, boolean active) {
        User u = new User();
        u.setUserId("u1");
        u.setEmail("gise@mail.com");
        u.setUserName("Gise");
        u.setPasswordHash(encoder.encode(password));
        u.setIsActive(active);
        return u;
    }

    @Test
    void registerHashesPasswordCreatesWardrobeAndReturnsToken() {
        when(userRepository.existsByEmail("gise@mail.com")).thenReturn(false);
        when(userService.registerUser(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserId("u1");
            u.setIsActive(true);
            return u;
        });

        AuthResponse response = authService.register(
                new RegisterRequest("  Gise@Mail.com ", "secreta123", "Gise", "Rosario"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userService).registerUser(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("gise@mail.com");
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("secreta123");
        assertThat(encoder.matches("secreta123", saved.getValue().getPasswordHash())).isTrue();

        ArgumentCaptor<Wardrobe> wardrobe = ArgumentCaptor.forClass(Wardrobe.class);
        verify(wardrobeRepository).save(wardrobe.capture());
        assertThat(wardrobe.getValue().getName()).isEqualTo("Mi armario");
        assertThat(wardrobe.getValue().getUser().getUserId()).isEqualTo("u1");

        assertThat(response.userId()).isEqualTo("u1");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(jwtService.extractUserId(response.accessToken())).isEqualTo("u1");
        assertThat(response.subscriptionType()).isEqualTo("FREE");
    }

    @Test
    void registerWithExistingEmailIsConflict() {
        when(userRepository.existsByEmail("gise@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("gise@mail.com", "secreta123", "Gise", null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(userService, never()).registerUser(any());
    }

    @Test
    void loginWithRightPasswordReturnsToken() {
        when(userRepository.findByEmail("gise@mail.com")).thenReturn(Optional.of(existing("secreta123", true)));

        AuthResponse response = authService.login(new LoginRequest("GISE@mail.com", "secreta123"));

        assertThat(jwtService.extractUserId(response.accessToken())).isEqualTo("u1");
    }

    @Test
    void loginWithWrongPasswordIsUnauthorized() {
        when(userRepository.findByEmail("gise@mail.com")).thenReturn(Optional.of(existing("secreta123", true)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("gise@mail.com", "otra")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void loginWithUnknownEmailGivesTheSameMessage() {
        when(userRepository.findByEmail("nadie@mail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nadie@mail.com", "x")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(AuthService.BAD_CREDENTIALS);
    }

    @Test
    void loginOfDeactivatedAccountIsForbidden() {
        when(userRepository.findByEmail("gise@mail.com")).thenReturn(Optional.of(existing("secreta123", false)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("gise@mail.com", "secreta123")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }
}
