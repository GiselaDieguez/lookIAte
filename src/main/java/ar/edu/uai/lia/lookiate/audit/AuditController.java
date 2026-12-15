package ar.edu.uai.lia.lookiate.audit;

import ar.edu.uai.lia.lookiate.audit.dto.ActivityView;
import ar.edu.uai.lia.lookiate.audit.dto.AuditedUserView;
import ar.edu.uai.lia.lookiate.audit.dto.BitacoraEntryView;
import ar.edu.uai.lia.lookiate.audit.dto.PageView;
import ar.edu.uai.lia.lookiate.audit.dto.UserVersionView;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

/**
 * Auditoría. Permisos (SecurityConfig): /admin/bitacora/** → BITACORA_VER;
 * GET /admin/audit/** → AUDITORIA_VER; restaurar → USUARIOS_GESTIONAR.
 */
@RestController
@RequestMapping("/admin")
public class AuditController {

    /** Las fechas del filtro son días de Argentina. */
    static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");

    private final BitacoraService bitacora;
    private final UserChangeService changes;
    private final AccessGuard accessGuard;

    public AuditController(BitacoraService bitacora, UserChangeService changes, AccessGuard accessGuard) {
        this.bitacora = bitacora;
        this.changes = changes;
        this.accessGuard = accessGuard;
    }

    /** Búsqueda combinada en la bitácora. Todos los filtros son opcionales; "to" incluye ese día. */
    @GetMapping("/bitacora")
    public PageView<BitacoraEntryView> bitacora(
            @RequestParam(required = false) String user,
            @RequestParam(required = false) Activity activity,
            @RequestParam(required = false) AuditModule module,
            @RequestParam(required = false) Criticality criticality,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String text,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var filter = new BitacoraFilter(user, activity, module, criticality,
                from == null ? null : from.atStartOfDay(ZONE).toInstant(),
                to == null ? null : to.plusDays(1).atStartOfDay(ZONE).toInstant(), text);
        return bitacora.search(filter, page, size);
    }

    /** Catálogo de actividades, para el filtro. */
    @GetMapping("/bitacora/activities")
    public List<ActivityView> activities() {
        return Arrays.stream(Activity.values()).map(ActivityView::of).toList();
    }

    @GetMapping("/audit/users")
    public List<AuditedUserView> auditedUsers() {
        return changes.users();
    }

    @GetMapping("/audit/users/{userId}/versions")
    public List<UserVersionView> versions(@PathVariable String userId) {
        return changes.history(userId);
    }

    @LogActivity(Activity.RESTAURACION_USUARIO)
    @PostMapping("/audit/users/{userId}/versions/{version}/restore")
    public UserVersionView restore(@PathVariable String userId, @PathVariable int version) {
        return changes.restore(userId, version, accessGuard.currentUserId());
    }
}
