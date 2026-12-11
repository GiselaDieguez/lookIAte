package ar.edu.uai.lia.lookiate.security.permission;

import ar.edu.uai.lia.lookiate.model.Permission;
import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.model.PermissionGroup;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.PermissionRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.security.permission.dto.GroupRequest;
import ar.edu.uai.lia.lookiate.security.permission.dto.PermissionNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static ar.edu.uai.lia.lookiate.security.permission.Permissions.*;

/** Grupos y permisos (patrón Composite) y su asignación a usuarios. */
@Service
public class PermissionService {

    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;

    public PermissionService(PermissionRepository permissionRepository, UserRepository userRepository) {
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
    }

    /**
     * Crea los permisos del catálogo y los grupos del sistema si todavía no existen.
     * Idempotente: se corre en cada arranque.
     */
    @Transactional
    public void ensureDefaults() {
        for (Permission permission : Permissions.catalog()) {
            if (permissionRepository.findById(permission.getId()).isEmpty()) {
                permissionRepository.save(permission);
            }
        }
        group(GROUP_CLIENTE, "Cliente", "Uso normal de la app",
                ARMARIO_GESTIONAR, OUTFIT_GESTIONAR, IA_GENERAR, EXPLORAR_INTERACTUAR, PERFIL_GESTIONAR);
        group(GROUP_SEGURIDAD, "Seguridad", "Administración de usuarios y grupos",
                USUARIOS_GESTIONAR, GRUPOS_GESTIONAR);
        group(GROUP_AUDITORIA, "Auditoría", "Consulta de auditoría, bitácora y reportes",
                AUDITORIA_VER, BITACORA_VER, REPORTES_VER);
        // El administrador contiene otros grupos: así se ve el anidamiento del Composite.
        group(GROUP_ADMINISTRADOR, "Administrador", "Acceso total a la administración del sistema",
                GROUP_SEGURIDAD, GROUP_AUDITORIA, BACKUP_GESTIONAR);
    }

    private void group(String id, String name, String description, String... memberIds) {
        if (permissionRepository.findById(id).isPresent()) {
            return;
        }
        PermissionGroup group = new PermissionGroup(id, name, description, true);
        for (String memberId : memberIds) {
            group.add(find(memberId));
        }
        permissionRepository.save(group);
    }

    /** Grupo que recibe todo usuario que se registra desde la app. */
    @Transactional
    public PermissionComponent clientProfile() {
        return permissionRepository.findById(GROUP_CLIENTE).orElseGet(() -> {
            ensureDefaults();
            return find(GROUP_CLIENTE);
        });
    }

    /** Raíces del árbol: los componentes que no están dentro de ningún grupo. */
    public List<PermissionNode> tree() {
        List<PermissionComponent> all = permissionRepository.findAll();
        Set<PermissionComponent> nested = new LinkedHashSet<>();
        all.stream().filter(c -> c instanceof PermissionGroup)
                .forEach(g -> nested.addAll(((PermissionGroup) g).getMembers()));
        return all.stream()
                .filter(c -> !nested.contains(c))
                .sorted(Comparator.comparing(PermissionComponent::isComposite).reversed()
                        .thenComparing(PermissionComponent::getName))
                .map(PermissionNode::of)
                .toList();
    }

    /** Todos los grupos, cada uno con su subárbol. */
    public List<PermissionNode> groups() {
        return permissionRepository.findAll().stream()
                .filter(PermissionComponent::isComposite)
                .sorted(Comparator.comparing(PermissionComponent::getName))
                .map(PermissionNode::of)
                .toList();
    }

    /** Permisos simples del catálogo. */
    public List<PermissionNode> permissions() {
        return permissionRepository.findAll().stream()
                .filter(c -> !c.isComposite())
                .sorted(Comparator.comparing(PermissionComponent::getName))
                .map(PermissionNode::of)
                .toList();
    }

    @Transactional
    public PermissionNode createGroup(GroupRequest request) {
        checkUniqueName(request.name(), null);
        PermissionGroup group = new PermissionGroup(UUID.randomUUID().toString(), request.name().trim(),
                blankToNull(request.description()), false);
        setMembers(group, request.memberIds());
        return PermissionNode.of(permissionRepository.save(group));
    }

    @Transactional
    public PermissionNode updateGroup(String groupId, GroupRequest request) {
        PermissionGroup group = findGroup(groupId);
        checkUniqueName(request.name(), groupId);
        group.setName(request.name().trim());
        group.setDescription(blankToNull(request.description()));
        setMembers(group, request.memberIds());
        return PermissionNode.of(permissionRepository.save(group));
    }

    /** Borra un grupo creado por un administrador; lo saca de otros grupos y de los usuarios. */
    @Transactional
    public void deleteGroup(String groupId) {
        PermissionGroup group = findGroup(groupId);
        if (group.isSystem()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El grupo \"" + group.getName() + "\" es del sistema y no se puede borrar");
        }
        for (PermissionComponent c : permissionRepository.findAll()) {
            if (c instanceof PermissionGroup parent && parent.getMembers().contains(group)) {
                parent.remove(group);
                permissionRepository.save(parent);
            }
        }
        for (User user : userRepository.findAll()) {
            if (user.getProfiles().remove(group)) {
                userRepository.save(user);
            }
        }
        permissionRepository.delete(groupId);
    }

    /** Reemplaza los perfiles de un usuario. Un administrador no puede quitarse a sí mismo la gestión de usuarios. */
    @Transactional
    public User assignProfiles(String userId, List<String> profileIds, String currentUserId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        Set<PermissionComponent> profiles = findAll(profileIds);
        if (userId.equals(currentUserId)
                && profiles.stream().noneMatch(p -> p.permissionCodes().contains(USUARIOS_GESTIONAR))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No podés quitarle a tu propia cuenta el permiso de administrar usuarios");
        }
        user.getProfiles().clear();
        user.getProfiles().addAll(profiles);
        return userRepository.save(user);
    }

    public Set<PermissionComponent> findAll(List<String> ids) {
        Set<PermissionComponent> result = new LinkedHashSet<>();
        if (ids != null) {
            ids.forEach(id -> result.add(find(id)));
        }
        return result;
    }

    private void setMembers(PermissionGroup group, List<String> memberIds) {
        try {
            group.replaceMembers(findAll(memberIds));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private void checkUniqueName(String name, String exceptId) {
        boolean taken = permissionRepository.findAll().stream()
                .filter(PermissionComponent::isComposite)
                .anyMatch(g -> g.getName().equalsIgnoreCase(name.trim()) && !g.getId().equals(exceptId));
        if (taken) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un grupo llamado \"" + name.trim() + "\"");
        }
    }

    private PermissionComponent find(String id) {
        return permissionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso o grupo inexistente: " + id));
    }

    private PermissionGroup findGroup(String id) {
        if (permissionRepository.findById(id).orElse(null) instanceof PermissionGroup group) {
            return group;
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grupo no encontrado: " + id);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
