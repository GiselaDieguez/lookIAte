package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.BitacoraService;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import ar.edu.uai.lia.lookiate.security.dto.AuthResponse;
import ar.edu.uai.lia.lookiate.security.dto.LoginRequest;
import ar.edu.uai.lia.lookiate.security.dto.RegisterRequest;
import ar.edu.uai.lia.lookiate.security.permission.PermissionService;
import ar.edu.uai.lia.lookiate.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/** Registro y login (Fase 6.1). */
@Service
public class AuthService {

    static final String BAD_CREDENTIALS = "Email o contraseña incorrectos";

    private final UserRepository userRepository;
    private final WardrobeRepository wardrobeRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PermissionService permissionService;
    private final BitacoraService bitacora;

    public AuthService(UserRepository userRepository, WardrobeRepository wardrobeRepository,
                       UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService,
                       PermissionService permissionService, BitacoraService bitacora) {
        this.bitacora = bitacora;
        this.userRepository = userRepository;
        this.wardrobeRepository = wardrobeRepository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.permissionService = permissionService;
    }

    /** Crea el usuario (plan FREE, grupo Cliente) con su armario "Mi armario" y devuelve el token. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese email");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setUserName(request.userName().trim());
        user.setUserLocation(request.userLocation());
        user.getProfiles().add(permissionService.clientProfile());
        User saved = userService.registerUser(user);
        wardrobeRepository.save(AccessGuard.newWardrobe(saved));
        bitacora.record(Activity.REGISTRO, saved, null);
        return tokenFor(saved);
    }

    public AuthResponse login(LoginRequest request) {
        String email = normalize(request.email());
        var account = userRepository.findByEmail(email);
        User user = account
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            // Bitácora: con o sin cuenta (sirve para detectar intentos sobre emails ajenos).
            bitacora.record(Activity.LOGIN_FALLIDO, account.map(User::getUserId).orElse(null), email,
                    account.isPresent() ? "Contraseña incorrecta" : "Email sin cuenta");
            // Mismo mensaje si no existe el email o si la contraseña está mal,
            // para no revelar qué cuentas existen.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, BAD_CREDENTIALS);
        }
        if (!user.isActive()) {
            bitacora.record(Activity.LOGIN_CUENTA_DESACTIVADA, user, null);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta está desactivada");
        }
        bitacora.record(Activity.LOGIN, user, user.requiresPasswordChange() ? "Con contraseña temporal" : null);
        return tokenFor(user);
    }

    private AuthResponse tokenFor(User user) {
        return AuthResponse.of(jwtService.generateToken(user), jwtService.expiresInSeconds(), user);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
