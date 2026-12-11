package ar.edu.uai.lia.lookiate.model;

import ar.edu.uai.lia.lookiate.backup.BackupType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Catálogo de backups (T07): un registro por archivo físico. El hash SHA-256 permite
 * comprobar antes de restaurar que el archivo no se dañó ni se modificó.
 */
@Entity
@Table(name = "backups")
@Getter
@Setter
@NoArgsConstructor
public class BackupRecord {

    @Id
    private String id;

    private String fileName;

    @Enumerated(EnumType.STRING)
    private BackupType type;

    private Instant createdAt;
    private String createdBy;
    private long sizeBytes;
    private String sha256;
    private int tableCount;
    private long rowCount;

    private Instant lastVerifiedAt;
    private Boolean lastVerificationOk;
    private Instant lastRestoredAt;
    private String lastRestoredBy;

    public BackupRecord(String fileName, BackupType type, Instant createdAt, String createdBy) {
        this.id = UUID.randomUUID().toString();
        this.fileName = fileName;
        this.type = type;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }
}
