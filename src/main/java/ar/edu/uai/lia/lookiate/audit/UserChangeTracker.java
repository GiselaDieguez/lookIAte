package ar.edu.uai.lia.lookiate.audit;

import ar.edu.uai.lia.lookiate.model.FieldChange;
import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.model.UserHistory;
import ar.edu.uai.lia.lookiate.repository.UserHistoryRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.UserJpaRepository;
import ar.edu.uai.lia.lookiate.security.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Control de cambios del usuario (T06b). UserRepositoryImpl lo llama en cada save: si el
 * estado auditado cambió respecto de la última versión, guarda una versión nueva.
 * Usa UserJpaRepository (y no UserRepository) para no generar una dependencia circular.
 */
@Component
public class UserChangeTracker {

    /** Campos auditados, en el orden en que se muestran. */
    public static final String EMAIL = "email";
    public static final String NAME = "userName";
    public static final String LOCATION = "userLocation";
    public static final String PLAN = "subscriptionType";
    public static final String ACTIVE = "active";
    public static final String PROFILES = "profiles";
    /** Ids de los perfiles: no se muestran (los nombres sí), se usan para restaurar. */
    public static final String PROFILE_IDS = "profileIds";
    public static final String TEMPORARY_PASSWORD = "mustChangePassword";
    /** Nunca se guarda la contraseña (ni su hash): solo cuántas veces cambió. */
    public static final String PASSWORD = "password";

    public static final Map<String, String> LABELS = labels();

    static final String YES = "Sí";
    static final String NO = "No";
    static final String SYSTEM = "Sistema";

    private final UserHistoryRepository historyRepository;
    private final UserJpaRepository users;
    private final Clock clock = Clock.systemUTC();
    private final ThreadLocal<ChangeOperation> forcedOperation = new ThreadLocal<>();
    private final ThreadLocal<Boolean> systemActor = new ThreadLocal<>();

    public UserChangeTracker(UserHistoryRepository historyRepository, UserJpaRepository users) {
        this.historyRepository = historyRepository;
        this.users = users;
    }

    /** Guarda una versión si el estado auditado cambió. */
    public void recordIfChanged(User user) {
        Map<String, String> state = snapshot(user);
        Optional<UserHistory> last = historyRepository.findLatest(user.getUserId());
        if (last.isPresent() && last.get().getState().equals(state)) {
            return;
        }
        ChangeOperation operation = Optional.ofNullable(forcedOperation.get())
                .orElseGet(() -> operationFor(last.map(UserHistory::getState).orElse(null), state));
        String[] actor = currentActor(user);
        save(user.getUserId(), last, operation, actor[0], actor[1], state);
    }

    /** Ejecuta la acción registrando los cambios a nombre del sistema (tareas de arranque). */
    public void asSystem(Runnable action) {
        systemActor.set(true);
        try {
            action.run();
        } finally {
            systemActor.remove();
        }
    }

    /** Primera versión de un usuario que ya existía antes del control de cambios. */
    public void recordBaselineIfMissing(User user) {
        if (historyRepository.findLatest(user.getUserId()).isEmpty()) {
            save(user.getUserId(), Optional.empty(), ChangeOperation.ESTADO_INICIAL, null, SYSTEM, snapshot(user));
        }
    }

    /** Ejecuta la acción registrando los cambios con la operación indicada (ej.: RESTAURACION). */
    public <T> T withOperation(ChangeOperation operation, Supplier<T> action) {
        forcedOperation.set(operation);
        try {
            return action.get();
        } finally {
            forcedOperation.remove();
        }
    }

    /** Estado auditado del usuario. No incluye datos de uso (generaciones con IA) ni el hash. */
    public static Map<String, String> snapshot(User user) {
        Map<String, String> s = new LinkedHashMap<>();
        s.put(EMAIL, nullToEmpty(user.getEmail()));
        s.put(NAME, nullToEmpty(user.getUserName()));
        s.put(LOCATION, nullToEmpty(user.getUserLocation()));
        s.put(PLAN, user.plan().name());
        s.put(ACTIVE, user.isActive() ? YES : NO);
        s.put(PROFILES, String.join(", ", user.getProfileNames()));
        s.put(PROFILE_IDS, String.join(",", user.getProfiles().stream()
                .map(PermissionComponent::getId).sorted().toList()));
        s.put(TEMPORARY_PASSWORD, user.requiresPasswordChange() ? YES : NO);
        s.put(PASSWORD, "Versión " + user.credentialsVersion());
        return s;
    }

    private void save(String userId, Optional<UserHistory> last, ChangeOperation operation,
                      String actorId, String actorEmail, Map<String, String> state) {
        int version = last.map(h -> h.getVersion() + 1).orElse(1);
        List<FieldChange> changes = diff(last.map(UserHistory::getState).orElse(null), state);
        historyRepository.save(new UserHistory(userId, version, operation, clock.instant(),
                actorId, actorEmail, state, changes));
    }

    static List<FieldChange> diff(Map<String, String> before, Map<String, String> after) {
        List<FieldChange> changes = new ArrayList<>();
        after.forEach((field, value) -> {
            String old = before == null ? null : before.get(field);
            if (!PROFILE_IDS.equals(field) && !Objects.equals(old, value)) {
                changes.add(new FieldChange(field, old, value));
            }
        });
        return changes;
    }

    private static ChangeOperation operationFor(Map<String, String> before, Map<String, String> after) {
        if (before == null) {
            return ChangeOperation.ALTA;
        }
        String was = before.get(ACTIVE);
        String is = after.get(ACTIVE);
        if (YES.equals(was) && NO.equals(is)) {
            return ChangeOperation.BAJA;
        }
        if (NO.equals(was) && YES.equals(is)) {
            return ChangeOperation.REACTIVACION;
        }
        return ChangeOperation.MODIFICACION;
    }

    /** {id, email} de quien hizo el cambio. Sin sesión (registro, recuperación) es el propio usuario. */
    private String[] currentActor(User user) {
        if (Boolean.TRUE.equals(systemActor.get())) {
            return new String[]{null, SYSTEM};
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser u) {
            String email = u.userId().equals(user.getUserId()) ? user.getEmail()
                    : users.findById(u.userId()).map(User::getEmail).orElse(null);
            return new String[]{u.userId(), email};
        }
        return new String[]{user.getUserId(), user.getEmail()};
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static Map<String, String> labels() {
        Map<String, String> l = new LinkedHashMap<>();
        l.put(EMAIL, "Email");
        l.put(NAME, "Nombre");
        l.put(LOCATION, "Ciudad");
        l.put(PLAN, "Plan");
        l.put(ACTIVE, "Activo");
        l.put(PROFILES, "Perfiles");
        l.put(TEMPORARY_PASSWORD, "Contraseña temporal");
        l.put(PASSWORD, "Contraseña");
        return Map.copyOf(l);
    }
}
