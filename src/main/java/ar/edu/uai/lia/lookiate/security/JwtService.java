package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Genera y valida los JWT de acceso (firmados con HMAC-SHA256). */
@Service
public class JwtService {

    static final String ISSUER = "lookIAte";
    /** Claim con la versión de las credenciales del usuario (ver User.credentialsVersion). */
    static final String CREDENTIALS_VERSION = "cv";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final Duration expiration;
    private final Clock clock;

    @Autowired
    public JwtService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    JwtService(JwtProperties properties, Clock clock) {
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "security.jwt.secret (variable JWT_SECRET) debe tener al menos " + MIN_SECRET_BYTES + " caracteres");
        }
        if (properties.expirationMinutes() <= 0) {
            throw new IllegalStateException("security.jwt.expiration-minutes debe ser mayor a 0");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = Duration.ofMinutes(properties.expirationMinutes());
        this.clock = clock;
    }

    /** Token de acceso: subject = userId. */
    public String generateToken(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(user.getUserId())
                .claim(CREDENTIALS_VERSION, user.credentialsVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)))
                .signWith(key)
                .compact();
    }

    /**
     * Devuelve el userId del token.
     *
     * @throws JwtException si el token está mal formado, vencido o con firma inválida.
     */
    public String extractUserId(String token) {
        return parse(token).userId();
    }

    /** userId y versión de credenciales del token. Mismas validaciones que {@link #extractUserId}. */
    public TokenClaims parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new JwtException("El token no tiene usuario");
        }
        // Tokens anteriores a este claim cuentan como versión 0.
        Integer version = claims.get(CREDENTIALS_VERSION, Integer.class);
        return new TokenClaims(subject, version == null ? 0 : version);
    }

    public record TokenClaims(String userId, int credentialsVersion) {
    }

    public long expiresInSeconds() {
        return expiration.toSeconds();
    }
}
