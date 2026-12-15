package ar.edu.uai.lia.lookiate.dto;

import ar.edu.uai.lia.lookiate.model.Outfit;
import lombok.Getter;

/**
 * Respuesta de la generación de outfits hacia la app (CU-002).
 * <ul>
 *   <li>outfit != null: se generó un outfit con prendas del armario; message trae la explicación de la IA.</li>
 *   <li>outfit == null y needsDetails: el pedido no fue claro (curso alternativo 3.1).</li>
 *   <li>outfit == null y !needsDetails: no hay prendas o no se pudo armar un outfit coherente (5.1 / 6.1).</li>
 * </ul>
 */
@Getter
public class OutfitGenerationResult {

    private final Outfit outfit;
    private final String message;
    private final boolean needsDetails;

    private OutfitGenerationResult(Outfit outfit, String message, boolean needsDetails) {
        this.outfit = outfit;
        this.message = message;
        this.needsDetails = needsDetails;
    }

    public static OutfitGenerationResult generated(Outfit outfit, String explanation) {
        return new OutfitGenerationResult(outfit, explanation, false);
    }

    public static OutfitGenerationResult needsDetails(String message) {
        return new OutfitGenerationResult(null, message, true);
    }

    public static OutfitGenerationResult notPossible(String message) {
        return new OutfitGenerationResult(null, message, false);
    }
}
