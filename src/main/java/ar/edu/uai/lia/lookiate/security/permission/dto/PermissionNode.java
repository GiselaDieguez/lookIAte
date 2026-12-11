package ar.edu.uai.lia.lookiate.security.permission.dto;

import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.model.PermissionGroup;

import java.util.Comparator;
import java.util.List;

/** Nodo del árbol de permisos (lo que la app dibuja como TreeView, de forma recursiva). */
public record PermissionNode(String id, String name, String description, String type,
                             boolean system, List<PermissionNode> children) {

    public static PermissionNode of(PermissionComponent component) {
        if (component instanceof PermissionGroup group) {
            List<PermissionNode> children = group.getMembers().stream()
                    .sorted(Comparator.comparing(PermissionComponent::isComposite).reversed()
                            .thenComparing(PermissionComponent::getName))
                    .map(PermissionNode::of)
                    .toList();
            return new PermissionNode(group.getId(), group.getName(), group.getDescription(), "GROUP",
                    group.isSystem(), children);
        }
        return new PermissionNode(component.getId(), component.getName(), component.getDescription(),
                "PERMISSION", true, List.of());
    }
}
