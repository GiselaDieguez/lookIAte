package ar.edu.uai.lia.lookiate.audit.dto;

import ar.edu.uai.lia.lookiate.audit.Activity;

/** Una actividad del catálogo (para el filtro de la bitácora). */
public record ActivityView(String code, String description, String module, String moduleLabel,
                           String criticality) {

    public static ActivityView of(Activity a) {
        return new ActivityView(a.name(), a.getDescription(), a.getModule().name(),
                a.getModule().getLabel(), a.getCriticality().name());
    }
}
