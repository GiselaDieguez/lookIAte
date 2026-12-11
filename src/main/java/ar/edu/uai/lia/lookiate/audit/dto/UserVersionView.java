package ar.edu.uai.lia.lookiate.audit.dto;

import ar.edu.uai.lia.lookiate.audit.UserChangeTracker;
import ar.edu.uai.lia.lookiate.model.UserHistory;

import java.time.Instant;
import java.util.List;

/** Una versión del historial de un usuario, lista para mostrar. */
public record UserVersionView(int version, String operation, String operationLabel, Instant changedAt,
                              String actorEmail, List<Change> changes, List<Field> state) {

    public record Change(String field, String label, String oldValue, String newValue) {
    }

    public record Field(String field, String label, String value) {
    }

    public static UserVersionView of(UserHistory h) {
        List<Change> changes = h.getChanges().stream()
                .map(c -> new Change(c.getField(), label(c.getField()), c.getOldValue(), c.getNewValue()))
                .toList();
        List<Field> state = h.getState().entrySet().stream()
                .filter(e -> UserChangeTracker.LABELS.containsKey(e.getKey()))
                .map(e -> new Field(e.getKey(), label(e.getKey()), e.getValue()))
                .toList();
        return new UserVersionView(h.getVersion(), h.getOperation().name(), h.getOperation().getLabel(),
                h.getChangedAt(), h.getActorEmail(), changes, state);
    }

    private static String label(String field) {
        return UserChangeTracker.LABELS.getOrDefault(field, field);
    }
}
