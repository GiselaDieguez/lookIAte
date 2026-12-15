package ar.edu.uai.lia.lookiate.security.permission.dto;

import ar.edu.uai.lia.lookiate.model.PermissionComponent;
import ar.edu.uai.lia.lookiate.model.User;

import java.util.List;
import java.util.Set;

/** Usuario visto desde la administración de seguridad. */
public record UserSummary(String userId, String email, String userName, boolean active,
                          String subscriptionType, List<String> profileIds, List<String> profileNames,
                          Set<String> permissions, boolean mustChangePassword) {

    public static UserSummary of(User user) {
        List<String> ids = user.getProfiles().stream().map(PermissionComponent::getId).sorted().toList();
        return new UserSummary(user.getUserId(), user.getEmail(), user.getUserName(), user.isActive(),
                user.plan().name(), ids, user.getProfileNames(), user.getPermissions(),
                user.requiresPasswordChange());
    }
}
