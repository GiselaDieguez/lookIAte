package ar.edu.uai.lia.lookiate.model;

import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;
import java.util.Set;

/**
 * Patrón Composite (módulo de seguridad): componente común a un permiso simple
 * ({@link Permission}, la hoja) y a un grupo de permisos ({@link PermissionGroup},
 * el compuesto). A un usuario se le asignan componentes, sin importar si son
 * permisos sueltos o grupos que a su vez contienen otros grupos.
 */
@Entity
@Table(name = "permission_components")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "component_type")
@Getter @Setter
public abstract class PermissionComponent {

    @Id
    private String id;
    private String name;
    private String description;

    /** Códigos de todos los permisos simples que incluye este componente (recursivo). */
    public abstract Set<String> permissionCodes();

    /** true si es un grupo (puede tener hijos). */
    public abstract boolean isComposite();

    /** true si este componente es {@code other} o lo contiene en algún nivel. */
    public abstract boolean includes(PermissionComponent other);

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof PermissionComponent c && Objects.equals(id, c.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
