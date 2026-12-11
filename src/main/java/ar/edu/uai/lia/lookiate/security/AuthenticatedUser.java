package ar.edu.uai.lia.lookiate.security;

/** Usuario autenticado por el JWT; es el principal del SecurityContext. */
public record AuthenticatedUser(String userId) {
}
