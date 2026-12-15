package ar.edu.uai.lia.lookiate.backup;

/** Origen de un backup del catálogo. */
public enum BackupType {
    MANUAL("Manual"),
    AUTOMATICO("Automático"),
    PRE_RESTAURACION("Previo a una restauración"),
    IMPORTADO("Importado");

    private final String label;

    BackupType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
