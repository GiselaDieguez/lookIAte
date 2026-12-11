package ar.edu.uai.lia.lookiate.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Outfit que el usuario decide guardar: la propuesta de la IA tal cual o editada
 * (CU-002 paso 8), con la visibilidad elegida (CU-006). visibility true = público.
 */
@Getter
@Setter
public class SaveOutfitRequest {

    private String userId;
    private List<String> garmentIds;
    private String occasion;
    private String outfitStyle;
    private String weather;
    private Boolean visibility;
}
