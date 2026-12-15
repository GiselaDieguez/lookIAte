package ar.edu.uai.lia.lookiate.backup.dto;

import ar.edu.uai.lia.lookiate.model.BackupRecord;

import java.time.Instant;

/** Backup del catálogo como lo muestra la app. fileAvailable = el archivo físico existe. */
public record BackupView(String id, String fileName, String type, String typeLabel, Instant createdAt,
                         String createdBy, long sizeBytes, String sha256, int tableCount, long rowCount,
                         boolean fileAvailable, Instant lastVerifiedAt, Boolean lastVerificationOk,
                         Instant lastRestoredAt, String lastRestoredBy) {

    public static BackupView of(BackupRecord r, boolean fileAvailable) {
        return new BackupView(r.getId(), r.getFileName(), r.getType().name(), r.getType().getLabel(),
                r.getCreatedAt(), r.getCreatedBy(), r.getSizeBytes(), r.getSha256(), r.getTableCount(),
                r.getRowCount(), fileAvailable, r.getLastVerifiedAt(), r.getLastVerificationOk(),
                r.getLastRestoredAt(), r.getLastRestoredBy());
    }
}
