package ar.edu.uai.lia.lookiate.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.UUID;

/**
 * Código de un solo uso para recuperar la contraseña ("Olvidé mi contraseña").
 * Solo se guarda el hash del código (BCrypt), nunca el código en claro.
 */
@Entity
@Table(name = "password_reset_codes")
@Getter
@NoArgsConstructor
public class PasswordResetCode {

    /** Intentos fallidos permitidos antes de invalidar el código. */
    public static final int MAX_ATTEMPTS = 5;

    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    private String codeHash;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant usedAt;
    private int attempts;

    public PasswordResetCode(User user, String codeHash, Instant now, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.user = user;
        this.codeHash = codeHash;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    /** Se puede usar: no se usó, no venció y no agotó los intentos. */
    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt) && attempts < MAX_ATTEMPTS;
    }

    /** Suma un intento fallido; al llegar al máximo el código queda invalidado. */
    public void registerFailedAttempt(Instant now) {
        attempts++;
        if (attempts >= MAX_ATTEMPTS) {
            usedAt = now;
        }
    }

    public void markUsed(Instant now) {
        usedAt = now;
    }
}
