package ar.edu.uai.lia.lookiate.audit.dto;

import java.time.Instant;

/** Usuario con historial (lista del control de cambios). */
public record AuditedUserView(String userId, String email, String userName, boolean active, int versions,
                              Instant lastChange, String lastOperationLabel, String lastActorEmail) {
}
