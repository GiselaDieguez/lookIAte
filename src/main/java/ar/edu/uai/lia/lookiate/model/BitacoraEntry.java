package ar.edu.uai.lia.lookiate.model;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.AuditModule;
import ar.edu.uai.lia.lookiate.audit.Criticality;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de la bitácora: fecha y hora, usuario, actividad e información asociada.
 * Módulo y criticidad se copian de la actividad para poder filtrar por ellos.
 */
@Entity
@Table(name = "bitacora", indexes = {
        @Index(name = "ix_bitacora_fecha", columnList = "occurredAt"),
        @Index(name = "ix_bitacora_usuario", columnList = "userEmail")})
@Getter
@NoArgsConstructor
public class BitacoraEntry {

    @Id
    private String id;

    private Instant occurredAt;

    /** null si la actividad la hizo alguien sin sesión (ej.: login fallido con un email inexistente). */
    private String userId;
    private String userEmail;

    @Enumerated(EnumType.STRING)
    private Activity activity;

    @Enumerated(EnumType.STRING)
    private AuditModule module;

    @Enumerated(EnumType.STRING)
    private Criticality criticality;

    @Column(length = 500)
    private String detail;

    private String ip;

    public BitacoraEntry(Instant occurredAt, String userId, String userEmail, Activity activity,
                         String detail, String ip) {
        this.id = UUID.randomUUID().toString();
        this.occurredAt = occurredAt;
        this.userId = userId;
        this.userEmail = userEmail;
        this.activity = activity;
        this.module = activity.getModule();
        this.criticality = activity.getCriticality();
        this.detail = detail == null || detail.length() <= 500 ? detail : detail.substring(0, 497) + "...";
        this.ip = ip;
    }
}
