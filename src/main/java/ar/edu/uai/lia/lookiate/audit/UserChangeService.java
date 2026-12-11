package ar.edu.uai.lia.lookiate.audit;

import ar.edu.uai.lia.lookiate.audit.dto.AuditedUserView;
import ar.edu.uai.lia.lookiate.audit.dto.UserVersionView;
import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.model.UserHistory;
import ar.edu.uai.lia.lookiate.repository.PermissionRepository;
import ar.edu.uai.lia.lookiate.repository.UserHistoryRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static ar.edu.uai.lia.lookiate.audit.UserChangeTracker.*;

/** Consulta del historial de usuarios y restauración de una versión anterior (T06b). */
@Service
public class UserChangeService {

    private final UserRepository userRepository;
    private final UserHistoryRepository historyRepository;
    private final PermissionRepository permissionRepository;
    private final UserChangeTracker tracker;

    public UserChangeService(UserRepository userRepository, UserHistoryRepository historyRepository,
                             PermissionRepository permissionRepository, UserChangeTracker tracker) {
        this.userRepository = userRepository;
        this.historyRepository = historyRepository;
        this.permissionRepository = permissionRepository;
        this.tracker = tracker;
    }

    /** Usuarios con su último cambio, del cambio más reciente al más viejo. */
    public List<AuditedUserView> users() {
        return userRepository.findAll().stream()
                .map(u -> {
                    List<UserHistory> versions = historyRepository.findByUser(u.getUserId());
                    UserHistory last = versions.isEmpty() ? null : versions.getFirst();
                    return new AuditedUserView(u.getUserId(), u.getEmail(), u.getUserName(), u.isActive(),
                            versions.size(), last == null ? null : last.getChangedAt(),
                            last == null ? null : last.getOperation().getLabel(),
                            last == null ? null : last.getActorEmail());
                })
                .sorted(Comparator.comparing(AuditedUserView::lastChange,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    public List<UserVersionView> history(String userId) {
        requireUser(userId);
        return historyRepository.findByUser(userId).stream().map(UserVersionView::of).toList();
    }

    /**
     * Vuelve el usuario al estado de una versión: nombre, ciudad, plan, activo y perfiles.
     * El email y la contraseña no se restauran (son credenciales). La restauración queda
     * como una versión nueva, así se puede deshacer.
     */
    @Transactional
    public UserVersionView restore(String userId, int version, String currentUserId) {
        if (userId.equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No podés restaurar tu propia cuenta");
        }
        User user = requireUser(userId);
        UserHistory target = historyRepository.findVersion(userId, version)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Versión no encontrada"));
        Map<String, String> state = target.getState();
        if (state.equals(snapshotWithoutCredentials(user, state))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya está en ese estado");
        }
        user.updateProfile(state.get(NAME), state.get(LOCATION));
        user.changeSubscription(state.get(PLAN));
        user.setIsActive(YES.equals(state.get(ACTIVE)));
        List<PermissionComponent> profiles = Arrays.stream(state.getOrDefault(PROFILE_IDS, "").split(","))
                .filter(id -> !id.isBlank())
                // Un grupo que ya no existe no se puede volver a asignar.
                .map(id -> permissionRepository.findById(id).orElse(null))
                .filter(Objects::nonNull)
                .toList();
        user.getProfiles().clear();
        user.getProfiles().addAll(profiles);
        tracker.withOperation(ChangeOperation.RESTAURACION, () -> userRepository.save(user));
        return historyRepository.findLatest(userId).map(UserVersionView::of).orElseThrow();
    }

    /** Estado actual, pero con email y contraseña de la versión (no se restauran). */
    private static Map<String, String> snapshotWithoutCredentials(User user, Map<String, String> target) {
        Map<String, String> current = new java.util.LinkedHashMap<>(snapshot(user));
        for (String credential : List.of(EMAIL, PASSWORD, TEMPORARY_PASSWORD)) {
            current.put(credential, target.get(credential));
        }
        return current;
    }

    private User requireUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }
}
