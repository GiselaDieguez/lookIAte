package ar.edu.uai.lia.lookiate.security.password;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.BitacoraService;
import ar.edu.uai.lia.lookiate.model.PasswordResetCode;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.PasswordResetCodeRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.security.JwtService;
import ar.edu.uai.lia.lookiate.security.dto.AuthResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

/**
 * Contraseñas: cambio por el propio usuario, blanqueo por un administrador y
 * recuperación con un código enviado por email.
 *
 * Cada cambio actualiza User.passwordChangedAt: los tokens emitidos antes dejan de valer
 * (se cierran las sesiones abiertas en otros dispositivos).
 */
@Service
public class PasswordService {

    static final Duration CODE_VALIDITY = Duration.ofMinutes(15);
    /** Tiempo mínimo entre dos pedidos de código para la misma cuenta. */
    static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    static final String INVALID_CODE = "El código no es válido o venció. Pedí uno nuevo.";
    static final int TEMPORARY_PASSWORD_LENGTH = 12;
    /** Sin caracteres que se confunden al dictarlos o copiarlos (0/O, 1/l/I). */
    private static final String TEMPORARY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final UserRepository userRepository;
    private final PasswordResetCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordRecoveryNotifier notifier;
    private final BitacoraService bitacora;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public PasswordService(UserRepository userRepository, PasswordResetCodeRepository codeRepository,
                           PasswordEncoder passwordEncoder, JwtService jwtService,
                           PasswordRecoveryNotifier notifier, BitacoraService bitacora) {
        this(userRepository, codeRepository, passwordEncoder, jwtService, notifier, bitacora, Clock.systemUTC());
    }

    PasswordService(UserRepository userRepository, PasswordResetCodeRepository codeRepository,
                    PasswordEncoder passwordEncoder, JwtService jwtService,
                    PasswordRecoveryNotifier notifier, BitacoraService bitacora, Clock clock) {
        this.bitacora = bitacora;
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.notifier = notifier;
        this.clock = clock;
    }

    /** Cambio hecho por el usuario logueado. Devuelve un token nuevo (el anterior deja de valer). */
    @Transactional
    public AuthResponse change(String userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        // 400 y no 401: un 401 haría que la app cierre la sesión.
        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no es correcta");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La nueva contraseña tiene que ser distinta de la actual");
        }
        user.changePassword(passwordEncoder.encode(newPassword), false, clock.instant());
        User saved = userRepository.save(user);
        return AuthResponse.of(jwtService.generateToken(saved), jwtService.expiresInSeconds(), saved);
    }

    /**
     * Blanqueo hecho por un administrador: genera una contraseña temporal que se muestra una
     * sola vez. El usuario tiene que cambiarla al entrar (hasta entonces no puede usar la app).
     */
    @Transactional
    public String adminReset(String userId, String currentUserId) {
        if (userId.equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Para tu propia cuenta usá Cambiar contraseña desde tu perfil");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        String temporary = temporaryPassword();
        user.changePassword(passwordEncoder.encode(temporary), true, clock.instant());
        userRepository.save(user);
        return temporary;
    }

    /**
     * "Olvidé mi contraseña": si el email es de una cuenta activa, genera un código y lo envía.
     * No informa si la cuenta existe (siempre responde lo mismo).
     */
    @Transactional
    public void requestRecovery(String email) {
        Optional<User> found = userRepository.findByEmail(normalize(email)).filter(User::isActive);
        if (found.isEmpty()) {
            bitacora.record(Activity.RECUPERACION_SOLICITADA, null, normalize(email), "Email sin cuenta activa");
            return;
        }
        User user = found.get();
        Instant now = clock.instant();
        boolean tooSoon = codeRepository.findLatestByUser(user.getUserId())
                .map(last -> last.getCreatedAt().plus(RESEND_INTERVAL).isAfter(now))
                .orElse(false);
        if (tooSoon) {
            bitacora.record(Activity.RECUPERACION_SOLICITADA, user, "No se reenvió: pedido repetido");
            return;
        }
        // Un código nuevo invalida los anteriores.
        codeRepository.findPendingByUser(user.getUserId()).forEach(old -> {
            old.markUsed(now);
            codeRepository.save(old);
        });
        String code = "%06d".formatted(random.nextInt(1_000_000));
        codeRepository.save(new PasswordResetCode(user, passwordEncoder.encode(code), now, now.plus(CODE_VALIDITY)));
        notifier.sendRecoveryCode(user, code, CODE_VALIDITY);
        bitacora.record(Activity.RECUPERACION_SOLICITADA, user, "Código enviado");
    }

    /**
     * Crea la nueva contraseña con el código recibido y deja al usuario logueado.
     * Los intentos fallidos se guardan aunque se responda error (noRollbackFor).
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse resetWithCode(String email, String code, String newPassword) {
        User user = userRepository.findByEmail(normalize(email)).filter(User::isActive).orElse(null);
        if (user == null) {
            bitacora.record(Activity.RECUPERACION_FALLIDA, null, normalize(email), "Email sin cuenta activa");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        }
        Instant now = clock.instant();
        PasswordResetCode resetCode = codeRepository.findPendingByUser(user.getUserId()).stream()
                .max(Comparator.comparing(PasswordResetCode::getCreatedAt))
                .filter(c -> c.isUsable(now))
                .orElse(null);
        if (resetCode == null) {
            bitacora.record(Activity.RECUPERACION_FALLIDA, user, "Sin código vigente");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        }
        if (!passwordEncoder.matches(code.trim(), resetCode.getCodeHash())) {
            resetCode.registerFailedAttempt(now);
            codeRepository.save(resetCode);
            bitacora.record(Activity.RECUPERACION_FALLIDA, user,
                    "Intento " + resetCode.getAttempts() + " de " + PasswordResetCode.MAX_ATTEMPTS);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        }
        resetCode.markUsed(now);
        codeRepository.save(resetCode);
        user.changePassword(passwordEncoder.encode(newPassword), false, now);
        User saved = userRepository.save(user);
        bitacora.record(Activity.RECUPERACION_COMPLETADA, saved, null);
        return AuthResponse.of(jwtService.generateToken(saved), jwtService.expiresInSeconds(), saved);
    }

    private String temporaryPassword() {
        StringBuilder sb = new StringBuilder(TEMPORARY_PASSWORD_LENGTH);
        for (int i = 0; i < TEMPORARY_PASSWORD_LENGTH; i++) {
            sb.append(TEMPORARY_ALPHABET.charAt(random.nextInt(TEMPORARY_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
