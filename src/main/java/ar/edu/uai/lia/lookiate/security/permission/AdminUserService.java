package ar.edu.uai.lia.lookiate.security.permission;

import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.security.permission.dto.CreateUserRequest;
import ar.edu.uai.lia.lookiate.security.permission.dto.UserSummary;
import ar.edu.uai.lia.lookiate.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** ABM de usuarios desde la administración de seguridad. */
@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final WardrobeRepository wardrobeRepository;
    private final UserService userService;
    private final PermissionService permissionService;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository, WardrobeRepository wardrobeRepository,
                            UserService userService, PermissionService permissionService,
                            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.wardrobeRepository = wardrobeRepository;
        this.userService = userService;
        this.permissionService = permissionService;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserSummary> list() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(u -> u.getEmail() == null ? "" : u.getEmail()))
                .map(UserSummary::of)
                .toList();
    }

    /** Alta hecha por un administrador. Sin perfiles indicados, el usuario queda como Cliente. */
    @Transactional
    public UserSummary create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese email");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setUserName(request.userName().trim());
        if (request.profileIds() == null || request.profileIds().isEmpty()) {
            user.getProfiles().add(permissionService.clientProfile());
        } else {
            user.getProfiles().addAll(permissionService.findAll(request.profileIds()));
        }
        User saved = userService.registerUser(user);
        wardrobeRepository.save(AccessGuard.newWardrobe(saved));
        return UserSummary.of(saved);
    }

    /** Baja lógica o reactivación. Nadie puede desactivar su propia cuenta desde acá. */
    @Transactional
    public UserSummary setActive(String userId, boolean active, String currentUserId) {
        if (!active && userId.equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No podés desactivar tu propia cuenta");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        user.setIsActive(active);
        return UserSummary.of(userRepository.save(user));
    }
}
