package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.security.dto.AuthResponse;
import ar.edu.uai.lia.lookiate.security.dto.ChangePasswordRequest;
import ar.edu.uai.lia.lookiate.security.dto.ForgotPasswordRequest;
import ar.edu.uai.lia.lookiate.security.dto.ResetPasswordRequest;
import ar.edu.uai.lia.lookiate.security.password.PasswordService;
import ar.edu.uai.lia.lookiate.security.dto.LoginRequest;
import ar.edu.uai.lia.lookiate.security.dto.RegisterRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final AccessGuard accessGuard;
    private final PasswordService passwordService;

    public AuthController(AuthService authService, AccessGuard accessGuard, PasswordService passwordService) {
        this.authService = authService;
        this.accessGuard = accessGuard;
        this.passwordService = passwordService;
    }

    /** Alta de cuenta. Público. */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    /** Login con email y contraseña. Público. */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /** Cambio de contraseña del usuario logueado. Devuelve un token nuevo. */
    @LogActivity(Activity.CAMBIO_CONTRASENA)
    @PostMapping("/password/change")
    public AuthResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return passwordService.change(accessGuard.currentUserId(), request.currentPassword(), request.newPassword());
    }

    /** "Olvidé mi contraseña": envía un código por email. Público; responde igual exista o no la cuenta. */
    @PostMapping("/password/forgot")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordService.requestRecovery(request.email());
        return ResponseEntity.accepted().body(Map.of("message",
                "Si el email corresponde a una cuenta, te enviamos un código para crear una nueva contraseña."));
    }

    /** Nueva contraseña con el código recibido. Público; deja al usuario logueado. */
    @PostMapping("/password/reset")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordService.resetWithCode(request.email(), request.code(), request.newPassword());
    }

    /**
     * Cierre de sesión. El JWT no se puede anular del lado del servidor (no hay sesión):
     * la app borra el token; este endpoint deja el registro en la bitácora.
     */
    @LogActivity(Activity.LOGOUT)
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }

    /** Datos del usuario logueado (la app lo usa al abrir para validar el token guardado). */
    @GetMapping("/me")
    public ResponseEntity<User> me() {
        return ResponseEntity.ok(accessGuard.currentUser());
    }
}
