package ar.edu.uai.lia.lookiate.backup.dto;

import java.util.List;

/** Resultado de verificar un backup: si está íntegro y qué contiene. */
public record VerificationResult(boolean ok, String message, List<TableCount> tables) {

    public record TableCount(String table, long rows) {
    }
}
