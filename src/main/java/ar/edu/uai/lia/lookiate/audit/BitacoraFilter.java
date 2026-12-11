package ar.edu.uai.lia.lookiate.audit;

import java.time.Instant;

/**
 * Criterios de búsqueda de la bitácora. Todos son opcionales y se combinan (AND).
 *
 * @param user  parte del email del usuario
 * @param text  parte del detalle o de la descripción de la actividad
 * @param from  desde (inclusive)
 * @param to    hasta (exclusive)
 */
public record BitacoraFilter(String user, Activity activity, AuditModule module, Criticality criticality,
                             Instant from, Instant to, String text) {
}
