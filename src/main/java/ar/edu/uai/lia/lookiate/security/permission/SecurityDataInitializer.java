package ar.edu.uai.lia.lookiate.security.permission;

import ar.edu.uai.lia.lookiate.audit.UserChangeTracker;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Al iniciar:
 * <ol>
 *   <li>registra el estado inicial de los usuarios en el control de cambios;</li>
 *   <li>crea los permisos y grupos del sistema que falten;</li>
 *   <li>a los usuarios sin perfil (cuentas anteriores al módulo) les asigna "Cliente";</li>
 *   <li>si están configuradas app.security.admin.email y app.security.admin.password
 *       (variables ADMIN_EMAIL y ADMIN_PASSWORD), crea esa cuenta de administrador si no existe.</li>
 * </ol>
 */
@Component
public class SecurityDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SecurityDataInitializer.class);

    private final PermissionService permissionService;
    private final UserChangeTracker changeTracker;
    private final UserRepository userRepository;
    private final WardrobeRepository wardrobeRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public SecurityDataInitializer(PermissionService permissionService, UserRepository userRepository,
                                   WardrobeRepository wardrobeRepository, UserService userService,
                                   PasswordEncoder passwordEncoder, UserChangeTracker changeTracker,
                                   @Value("${app.security.admin.email:}") String adminEmail,
                                   @Value("${app.security.admin.password:}") String adminPassword) {
        this.permissionService = permissionService;
        this.userRepository = userRepository;
        this.wardrobeRepository = wardrobeRepository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.changeTracker = changeTracker;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        changeTracker.asSystem(this::initialize);
    }

    private void initialize() {
        permissionService.ensureDefaults();
        // Usuarios anteriores al control de cambios: su estado actual queda como versión 1.
        userRepository.findAll().forEach(changeTracker::recordBaselineIfMissing);
        var client = permissionService.clientProfile();
        for (User user : userRepository.findAll()) {
            if (user.getProfiles().isEmpty()) {
                user.getProfiles().add(client);
                userRepository.save(user);
            }
        }
        createAdminIfConfigured();
    }

    private void createAdminIfConfigured() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        String email = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            return;
        }
        User admin = new User();
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setUserName("Administrador");
        admin.getProfiles().add(permissionService.clientProfile());
        admin.getProfiles().addAll(permissionService.findAll(java.util.List.of(Permissions.GROUP_ADMINISTRADOR)));
        User saved = userService.registerUser(admin);
        wardrobeRepository.save(AccessGuard.newWardrobe(saved));
        log.info("Cuenta de administrador creada: {}", email);
    }
}
