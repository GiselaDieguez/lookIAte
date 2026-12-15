package ar.edu.uai.lia.lookiate.model;

import ar.edu.uai.lia.lookiate.audit.ChangeOperation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Una versión del historial de un usuario (control de cambios, T06b): quién, cuándo, qué
 * cambió (valor anterior y nuevo) y el estado completo, para poder volver a él.
 * Guarda el userId sin clave foránea para que el historial sobreviva al usuario.
 */
@Entity
@Table(name = "user_history", indexes = @Index(name = "ix_user_history_user", columnList = "userId, version"))
@Getter
@NoArgsConstructor
public class UserHistory {

    @Id
    private String id;

    private String userId;
    private int version;

    @Enumerated(EnumType.STRING)
    private ChangeOperation operation;

    private Instant changedAt;
    private String actorId;
    private String actorEmail;

    /** Estado completo del usuario en esta versión (campo → valor). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_history_state", joinColumns = @JoinColumn(name = "history_id"))
    @MapKeyColumn(name = "field")
    @Column(name = "field_value", length = 1000)
    private Map<String, String> state = new LinkedHashMap<>();

    /** Campos que cambiaron respecto de la versión anterior. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_history_changes", joinColumns = @JoinColumn(name = "history_id"))
    @OrderColumn(name = "position")
    private List<FieldChange> changes = new ArrayList<>();

    public UserHistory(String userId, int version, ChangeOperation operation, Instant changedAt,
                       String actorId, String actorEmail, Map<String, String> state, List<FieldChange> changes) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.version = version;
        this.operation = operation;
        this.changedAt = changedAt;
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.state = new LinkedHashMap<>(state);
        this.changes = new ArrayList<>(changes);
    }
}
