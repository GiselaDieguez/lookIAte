package ar.edu.uai.lia.lookiate.audit;

/** Área de la app donde ocurrió la actividad registrada en la bitácora. */
public enum AuditModule {
    SEGURIDAD("Seguridad"),
    ADMINISTRACION("Administración"),
    ARMARIO("Armario"),
    OUTFITS("Outfits"),
    IA("Estilista IA"),
    EXPLORAR("Explorar"),
    PERFIL("Perfil"),
    RESGUARDO("Resguardo");

    private final String label;

    AuditModule(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
