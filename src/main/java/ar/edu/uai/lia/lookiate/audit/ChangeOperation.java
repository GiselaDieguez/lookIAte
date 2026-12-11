package ar.edu.uai.lia.lookiate.audit;

/** Tipo de cambio de una versión del historial (control de cambios, T06b). */
public enum ChangeOperation {
    ESTADO_INICIAL("Estado inicial"),
    ALTA("Alta"),
    MODIFICACION("Modificación"),
    BAJA("Baja"),
    REACTIVACION("Reactivación"),
    RESTAURACION("Restauración");

    private final String label;

    ChangeOperation(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
