package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.audit.Activity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Consultas agregadas para los reportes (cuentan en la base, sin traer imágenes). */
public interface ReportRepository {

    /** Momento y actividad de cada registro de la bitácora entre from (incluido) y to (excluido). */
    List<ActivityEvent> activityBetween(Instant from, Instant to);

    /** userId → cantidad de prendas. */
    Map<String, Long> garmentsByUser();

    /** userId → totales de outfits. */
    Map<String, OutfitTotals> outfitsByUser();

    /** userId → último registro de la actividad dada. */
    Map<String, Instant> lastActivityByUser(Activity activity);

    record ActivityEvent(Instant occurredAt, Activity activity) {
    }

    record OutfitTotals(long outfits, long publicOutfits, long likes) {
    }
}
