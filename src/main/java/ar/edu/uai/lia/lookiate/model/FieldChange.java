package ar.edu.uai.lia.lookiate.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un campo que cambió entre dos versiones: valor anterior y valor nuevo. */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class FieldChange {
    private String field;
    @Column(length = 1000)
    private String oldValue;
    @Column(length = 1000)
    private String newValue;
}
