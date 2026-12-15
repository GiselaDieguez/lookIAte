package ar.edu.uai.lia.lookiate.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del JWT (application.properties, prefijo security.jwt).
 *
 * @param secret            clave HMAC; mínimo 32 caracteres. En producción viene de la
 *                          variable de entorno JWT_SECRET y nunca se sube al repo.
 * @param expirationMinutes vigencia del token de acceso.
 */
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(String secret, long expirationMinutes) {
}
