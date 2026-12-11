package ar.edu.uai.lia.lookiate.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.NoArgsConstructor;

import java.util.Set;

/** Hoja del Composite: un permiso simple. Su id es el código (ej. ARMARIO_GESTIONAR). */
@Entity
@DiscriminatorValue("PERMISSION")
@NoArgsConstructor
public class Permission extends PermissionComponent {

    public Permission(String code, String name, String description) {
        setId(code);
        setName(name);
        setDescription(description);
    }

    public String getCode() {
        return getId();
    }

    @Override
    public Set<String> permissionCodes() {
        return Set.of(getId());
    }

    @Override
    public boolean isComposite() {
        return false;
    }

    @Override
    public boolean includes(PermissionComponent other) {
        return equals(other);
    }
}
