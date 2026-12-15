package ar.edu.uai.lia.lookiate.backup;

/** Backup dañado, incompleto o incompatible con la base actual. El mensaje se muestra al usuario. */
public class BackupException extends RuntimeException {
    public BackupException(String message) {
        super(message);
    }
}
