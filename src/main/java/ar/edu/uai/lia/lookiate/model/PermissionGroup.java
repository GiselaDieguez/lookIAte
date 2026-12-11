package ar.edu.uai.lia.lookiate.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * Compuesto del Composite: un grupo (perfil) que contiene permisos simples y/o
 * otros grupos. Sus permisos son la unión recursiva de los de sus miembros.
 */
@Entity
@DiscriminatorValue("GROUP")
@Getter @Setter
@NoArgsConstructor
public class PermissionGroup extends PermissionComponent {

    /** Grupo del sistema (lo crea la app al iniciar): se puede editar pero no borrar. */
    private Boolean system;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "permission_group_members",
            joinColumns = @JoinColumn(name = "group_id"),
            inverseJoinColumns = @JoinColumn(name = "member_id"))
    private Set<PermissionComponent> members = new HashSet<>();

    public PermissionGroup(String id, String name, String description, boolean system) {
        setId(id);
        setName(name);
        setDescription(description);
        this.system = system;
    }

    public boolean isSystem() {
        return Boolean.TRUE.equals(system);
    }

    /**
     * Agrega un miembro. Rechaza ciclos (un grupo no puede contenerse a sí mismo
     * ni directa ni indirectamente), porque el recorrido recursivo no terminaría.
     */
    public void add(PermissionComponent member) {
        if (member.includes(this)) {
            throw new IllegalArgumentException(
                    "El grupo \"" + getName() + "\" no puede contener a \"" + member.getName()
                            + "\" porque se formaría un ciclo");
        }
        members.add(member);
    }

    public void remove(PermissionComponent member) {
        members.remove(member);
    }

    public void replaceMembers(Set<? extends PermissionComponent> newMembers) {
        Set<PermissionComponent> previous = new LinkedHashSet<>(members);
        members.clear();
        try {
            newMembers.forEach(this::add);
        } catch (IllegalArgumentException e) {
            members.clear();
            members.addAll(previous);
            throw e;
        }
    }

    @Override
    public Set<String> permissionCodes() {
        Set<String> codes = new TreeSet<>();
        members.forEach(m -> codes.addAll(m.permissionCodes()));
        return codes;
    }

    @Override
    public boolean isComposite() {
        return true;
    }

    @Override
    public boolean includes(PermissionComponent other) {
        return equals(other) || members.stream().anyMatch(m -> m.includes(other));
    }
}
