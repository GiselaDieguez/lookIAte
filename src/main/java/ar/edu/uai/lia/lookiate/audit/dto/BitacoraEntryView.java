package ar.edu.uai.lia.lookiate.audit.dto;

import ar.edu.uai.lia.lookiate.model.BitacoraEntry;

import java.time.Instant;

/** Registro de la bitácora como lo muestra la app. */
public record BitacoraEntryView(String id, Instant occurredAt, String userId, String userEmail,
                                String activity, String activityDescription, String module,
                                String moduleLabel, String criticality, String detail, String ip) {

    public static BitacoraEntryView of(BitacoraEntry e) {
        return new BitacoraEntryView(e.getId(), e.getOccurredAt(), e.getUserId(), e.getUserEmail(),
                e.getActivity().name(), e.getActivity().getDescription(), e.getModule().name(),
                e.getModule().getLabel(), e.getCriticality().name(), e.getDetail(), e.getIp());
    }
}
