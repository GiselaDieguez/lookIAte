package ar.edu.uai.lia.lookiate.audit;

import ar.edu.uai.lia.lookiate.audit.dto.BitacoraEntryView;
import ar.edu.uai.lia.lookiate.audit.dto.PageView;
import ar.edu.uai.lia.lookiate.model.BitacoraEntry;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.BitacoraRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;

/** Bitácora (T06a): registra y busca la actividad de los usuarios. */
@Service
public class BitacoraService {

    private static final Logger log = LoggerFactory.getLogger(BitacoraService.class);
    static final int MAX_PAGE_SIZE = 200;

    private final BitacoraRepository repository;
    private final UserRepository userRepository;
    private final TransactionTemplate newTransaction;
    private final Clock clock = Clock.systemUTC();

    public BitacoraService(BitacoraRepository repository, UserRepository userRepository,
                           PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Actividad del usuario logueado. */
    public void record(Activity activity, String detail) {
        String userId = currentUserId();
        String email = userId == null ? null
                : userRepository.findById(userId).map(User::getEmail).orElse(null);
        record(activity, userId, email, detail);
    }

    /** Actividad de un usuario sin sesión (login, recuperación) o de un usuario conocido. */
    public void record(Activity activity, User user, String detail) {
        record(activity, user.getUserId(), user.getEmail(), detail);
    }

    /**
     * Transacción propia: el registro queda aunque la operación que lo generó falle
     * (por ejemplo, un login fallido). Si la bitácora falla, no se corta la operación.
     */
    public void record(Activity activity, String userId, String userEmail, String detail) {
        BitacoraEntry entry = new BitacoraEntry(clock.instant(), userId, userEmail, activity, detail, clientIp());
        try {
            newTransaction.executeWithoutResult(status -> repository.save(entry));
        } catch (RuntimeException e) {
            log.error("No se pudo registrar en la bitácora {}: {}", activity, e.getMessage());
        }
    }

    public PageView<BitacoraEntryView> search(BitacoraFilter filter, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        return PageView.of(repository.search(filter, Math.max(page, 0), safeSize).map(BitacoraEntryView::of));
    }

    private static String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AuthenticatedUser u ? u.userId() : null;
    }

    /** IP del cliente. Detrás del proxy de Render llega en X-Forwarded-For. */
    private static String clientIp() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
