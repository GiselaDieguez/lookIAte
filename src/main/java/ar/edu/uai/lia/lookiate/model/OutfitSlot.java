package ar.edu.uai.lia.lookiate.model;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lugar que ocupa una prenda en el outfit, deducido de la etiqueta "tipo de prenda".
 * Regla de outfit completo: (parte de arriba + parte de abajo, o vestido) + calzado.
 * El abrigo es opcional. Misma clasificación que la app (lookIAte-app, kindFromText).
 */
public enum OutfitSlot {
    TOP, BOTTOM, DRESS, LAYER, SHOES;

    public static OutfitSlot of(Garment garment) {
        String type = "";
        if (garment.getTags() != null) {
            for (Tag tag : garment.getTags()) {
                String t = tag.getTagType() == null ? "" : tag.getTagType().toLowerCase(Locale.ROOT);
                if (t.contains("tipo") || t.contains("prenda") || t.contains("categor")) {
                    type = tag.getTagValue() == null ? "" : tag.getTagValue();
                    break;
                }
            }
        }
        return fromText(type);
    }

    /** Sin tipo reconocible cuenta como parte de arriba (igual que en la app). */
    public static OutfitSlot fromText(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (has(t, "vestido", "dress", "enterito", "mono", "jumpsuit")) return DRESS;
        if (has(t, "blazer", "saco", "abrigo", "campera", "tapado", "chaqueta", "coat", "jacket")) return LAYER;
        if (has(t, "pollera", "falda", "skirt", "pantal", "jean", "short", "bermuda", "jogging", "calza")) return BOTTOM;
        if (has(t, "zapat", "calzado", "bota", "sandalia", "shoe", "sneaker", "mocas")) return SHOES;
        return TOP;
    }

    /**
     * Qué le falta al outfit para estar completo; lista vacía si está completo.
     * Ej.: ["calzado"] o ["una parte de abajo", "calzado"].
     */
    public static List<String> missingFor(List<Garment> garments) {
        Set<OutfitSlot> slots = EnumSet.noneOf(OutfitSlot.class);
        for (Garment g : garments) {
            slots.add(of(g));
        }
        List<String> missing = new ArrayList<>();
        if (!slots.contains(DRESS)) {
            if (!slots.contains(TOP)) missing.add("una parte de arriba");
            if (!slots.contains(BOTTOM)) missing.add("una parte de abajo");
        }
        if (!slots.contains(SHOES)) missing.add("calzado");
        return missing;
    }

    private static boolean has(String text, String... words) {
        for (String w : words) {
            if (text.contains(w)) return true;
        }
        return false;
    }
}
