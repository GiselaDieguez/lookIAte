package ar.edu.uai.lia.lookiate.report.dto;

import java.time.Instant;
import java.util.List;

/** Reporte de usuarios y uso de la app: resumen y una fila por usuario. */
public record UsageReport(Instant generatedAt, Summary summary, List<Row> users) {

    public record Summary(long users, long activeUsers, long premiumUsers, long garments, long outfits,
                          long publicOutfits, long likes) {
    }

    public record Row(String userId, String userName, String email, String plan, boolean active,
                      List<String> profiles, Instant createdAt, long garments, long outfits,
                      long publicOutfits, long likes, Instant lastLogin) {
    }
}
