package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "clave-de-prueba-solo-para-tests-0123456789";
    private static final Instant NOW = Instant.parse("2026-11-26T12:00:00Z");

    private static User user(String id) {
        User u = new User();
        u.setUserId(id);
        return u;
    }

    private static JwtService serviceAt(Instant instant, String secret) {
        return new JwtService(new JwtProperties(secret, 60), Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void tokenContainsTheUserId() {
        JwtService jwt = serviceAt(NOW, SECRET);

        String token = jwt.generateToken(user("u1"));

        assertThat(jwt.extractUserId(token)).isEqualTo("u1");
        assertThat(jwt.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = serviceAt(NOW, SECRET).generateToken(user("u1"));
        JwtService later = serviceAt(NOW.plus(Duration.ofMinutes(61)), SECRET);

        assertThatThrownBy(() -> later.extractUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = serviceAt(NOW, "otra-clave-distinta-de-al-menos-32-caracteres").generateToken(user("u1"));

        assertThatThrownBy(() -> serviceAt(NOW, SECRET).extractUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = serviceAt(NOW, SECRET);
        String token = jwt.generateToken(user("u1"));
        String tampered = token.substring(0, token.length() - 3) + "abc";

        assertThatThrownBy(() -> jwt.extractUserId(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsAtStartup() {
        assertThatThrownBy(() -> serviceAt(NOW, "corta"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }
}
