package ar.edu.uai.lia.lookiate.security.dto;

import ar.edu.uai.lia.lookiate.model.User;

/**
 * Respuesta de registro y login. La app guarda el token y lo manda en cada
 * request como "Authorization: Bearer &lt;accessToken&gt;".
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String userId,
        String email,
        String userName,
        String subscriptionType) {

    public static AuthResponse of(String token, long expiresInSeconds, User user) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, user.getUserId(),
                user.getEmail(), user.getUserName(), user.plan().name());
    }
}
