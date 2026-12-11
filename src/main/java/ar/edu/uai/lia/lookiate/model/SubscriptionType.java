package ar.edu.uai.lia.lookiate.model;

import java.util.Locale;

/**
 * Planes de suscripción (iteración 2) y sus límites de uso.
 * Un límite null significa "sin límite".
 */
public enum SubscriptionType {

    FREE(12, 5),
    PREMIUM(null, null);

    private final Integer maxSavedOutfits;
    private final Integer maxDailyAiGenerations;

    SubscriptionType(Integer maxSavedOutfits, Integer maxDailyAiGenerations) {
        this.maxSavedOutfits = maxSavedOutfits;
        this.maxDailyAiGenerations = maxDailyAiGenerations;
    }

    public Integer getMaxSavedOutfits() {
        return maxSavedOutfits;
    }

    public Integer getMaxDailyAiGenerations() {
        return maxDailyAiGenerations;
    }

    /** Acepta mayúsculas o minúsculas; vacío equivale a FREE. Lanza IllegalArgumentException si no existe. */
    public static SubscriptionType from(String value) {
        if (value == null || value.isBlank()) {
            return FREE;
        }
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
