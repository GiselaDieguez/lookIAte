package ar.edu.uai.lia.lookiate.security.permission;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.security.permission.dto.CreateUserRequest;
import ar.edu.uai.lia.lookiate.security.permission.dto.GroupRequest;
import ar.edu.uai.lia.lookiate.security.permission.dto.PermissionNode;
import ar.edu.uai.lia.lookiate.security.password.PasswordService;
import ar.edu.uai.lia.lookiate.security.permission.dto.ProfilesRequest;
import ar.edu.uai.lia.lookiate.security.permission.dto.TemporaryPasswordResponse;
import ar.edu.uai.lia.lookiate.security.permission.dto.UserSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administración de seguridad. Los permisos que exige cada ruta están en SecurityConfig:
 * /admin/users/** → USUARIOS_GESTIONAR; /admin/groups/** y /admin/permissions/** → GRUPOS_GESTIONAR.
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    private final PermissionService permissionService;
    private final AdminUserService adminUserService;
    private final AccessGuard accessGuard;
    private final PasswordService passwordService;

    public AdminController(PermissionService permissionService, AdminUserService adminUserService,
                           AccessGuard accessGuard, PasswordService passwordService) {
        this.passwordService = passwordService;
        this.permissionService = permissionService;
        this.adminUserService = adminUserService;
        this.accessGuard = accessGuard;
    }

    /** Árbol completo de permisos (raíces y sus hijos, recursivo). */
    @GetMapping("/permissions/tree")
    public List<PermissionNode> tree() {
        return permissionService.tree();
    }

    /** Permisos simples del catálogo. */
    @GetMapping("/permissions")
    public List<PermissionNode> permissions() {
        return permissionService.permissions();
    }

    @GetMapping("/groups")
    public List<PermissionNode> groups() {
        return permissionService.groups();
    }

    @LogActivity(Activity.ALTA_GRUPO)

    @PostMapping("/groups")
    public ResponseEntity<PermissionNode> createGroup(@Valid @RequestBody GroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(permissionService.createGroup(request));
    }

    @LogActivity(Activity.MODIFICACION_GRUPO)

    @PutMapping("/groups/{groupId}")
    public PermissionNode updateGroup(@PathVariable String groupId, @Valid @RequestBody GroupRequest request) {
        return permissionService.updateGroup(groupId, request);
    }

    @LogActivity(Activity.BAJA_GRUPO)

    @DeleteMapping("/groups/{groupId}")
    public ResponseEntity<Void> deleteGroup(@PathVariable String groupId) {
        permissionService.deleteGroup(groupId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users")
    public List<UserSummary> users() {
        return adminUserService.list();
    }

    @LogActivity(Activity.ALTA_USUARIO)

    @PostMapping("/users")
    public ResponseEntity<UserSummary> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminUserService.create(request));
    }

    @LogActivity(Activity.PERFILES_USUARIO)

    @PutMapping("/users/{userId}/profiles")
    public UserSummary assignProfiles(@PathVariable String userId, @RequestBody ProfilesRequest request) {
        return UserSummary.of(permissionService.assignProfiles(userId, request.profileIds(),
                accessGuard.currentUserId()));
    }

    /** Blanqueo: genera una contraseña temporal que el usuario debe cambiar al entrar. */
    @LogActivity(Activity.BLANQUEO_CONTRASENA)
    @PostMapping("/users/{userId}/password-reset")
    public TemporaryPasswordResponse resetPassword(@PathVariable String userId) {
        return new TemporaryPasswordResponse(passwordService.adminReset(userId, accessGuard.currentUserId()));
    }

    @LogActivity(Activity.ESTADO_USUARIO)

    @PatchMapping("/users/{userId}/active")
    public UserSummary setActive(@PathVariable String userId, @RequestParam boolean value) {
        return adminUserService.setActive(userId, value, accessGuard.currentUserId());
    }
}
