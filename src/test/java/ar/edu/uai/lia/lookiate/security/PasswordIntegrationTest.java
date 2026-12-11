package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.security.password.PasswordRecoveryNotifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contraseñas: cambio, blanqueo por un administrador y recuperación con código. */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordIntegrationTest {

    /** En lugar de mandar el email, guarda el último código por email. */
    static final Map<String, String> SENT_CODES = new ConcurrentHashMap<>();

    @TestConfiguration
    static class CapturingNotifierConfig {
        @Bean
        @Primary
        PasswordRecoveryNotifier capturingNotifier() {
            return (User user, String code, java.time.Duration validity) -> SENT_CODES.put(user.getEmail(), code);
        }
    }

    @Autowired
    private MockMvc mvc;

    private ResultActions postJson(String url, String token, String json) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            request.header("Authorization", token);
        }
        return mvc.perform(request);
    }

    private String login(String email, String password) throws Exception {
        MvcResult r = postJson("/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + field(r.getResponse().getContentAsString(), "accessToken");
    }

    /** {email, userId, token} de un cliente nuevo con contraseña "secreta123". */
    private String[] client() throws Exception {
        String email = "pass-" + UUID.randomUUID() + "@mail.com";
        MvcResult r = postJson("/auth/register", null,
                "{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Cli\"}".formatted(email))
                .andExpect(status().isCreated()).andReturn();
        String body = r.getResponse().getContentAsString();
        return new String[]{email, field(body, "userId"), "Bearer " + field(body, "accessToken")};
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertThat(m.find()).as("campo %s en %s", name, json).isTrue();
        return m.group(1);
    }

    @Test
    void changingThePasswordClosesOtherSessions() throws Exception {
        String[] c = client();
        // Contraseña actual incorrecta: 400 (no 401, para que la app no cierre la sesión).
        postJson("/auth/password/change", c[2], "{\"currentPassword\":\"otra-cosa\",\"newPassword\":\"nueva-clave-1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La contraseña actual no es correcta"));
        postJson("/auth/password/change", c[2], "{\"currentPassword\":\"secreta123\",\"newPassword\":\"secreta123\"}")
                .andExpect(status().isBadRequest());

        MvcResult changed = postJson("/auth/password/change", c[2],
                "{\"currentPassword\":\"secreta123\",\"newPassword\":\"nueva-clave-1\"}")
                .andExpect(status().isOk()).andReturn();
        String newToken = "Bearer " + field(changed.getResponse().getContentAsString(), "accessToken");

        mvc.perform(get("/auth/me").header("Authorization", c[2])).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/me").header("Authorization", newToken)).andExpect(status().isOk());
        postJson("/auth/login", null, "{\"email\":\"%s\",\"password\":\"secreta123\"}".formatted(c[0]))
                .andExpect(status().isUnauthorized());
        login(c[0], "nueva-clave-1");
    }

    @Test
    void anAdminResetForcesTheUserToChooseANewPassword() throws Exception {
        String admin = login("admin@lookiate.test", "admin-de-prueba-123");
        String[] c = client();

        MvcResult reset = mvc.perform(post("/admin/users/" + c[1] + "/password-reset").header("Authorization", admin))
                .andExpect(status().isOk()).andReturn();
        String temporary = field(reset.getResponse().getContentAsString(), "temporaryPassword");
        assertThat(temporary).hasSize(12);

        // La sesión anterior se cerró y la contraseña vieja ya no sirve.
        mvc.perform(get("/auth/me").header("Authorization", c[2])).andExpect(status().isUnauthorized());
        String token = login(c[0], temporary);
        mvc.perform(get("/auth/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
        // Hasta cambiarla no puede usar la app.
        mvc.perform(get("/user/" + c[1]).header("Authorization", token)).andExpect(status().isForbidden());

        MvcResult changed = postJson("/auth/password/change", token,
                "{\"currentPassword\":\"%s\",\"newPassword\":\"mi-clave-nueva\"}".formatted(temporary))
                .andExpect(status().isOk()).andReturn();
        String newToken = "Bearer " + field(changed.getResponse().getContentAsString(), "accessToken");
        mvc.perform(get("/auth/me").header("Authorization", newToken))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
        mvc.perform(get("/user/" + c[1]).header("Authorization", newToken)).andExpect(status().isOk());
    }

    @Test
    void anAdminCannotResetTheirOwnPasswordAndClientsCannotResetAnyone() throws Exception {
        String admin = login("admin@lookiate.test", "admin-de-prueba-123");
        String adminId = field(mvc.perform(get("/auth/me").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "userId");
        mvc.perform(post("/admin/users/" + adminId + "/password-reset").header("Authorization", admin))
                .andExpect(status().isConflict());

        String[] c = client();
        mvc.perform(post("/admin/users/" + adminId + "/password-reset").header("Authorization", c[2]))
                .andExpect(status().isForbidden());
    }

    @Test
    void forgotPasswordSendsACodeThatWorksOnlyOnce() throws Exception {
        String[] c = client();
        String ok = "Si el email corresponde a una cuenta, te enviamos un código para crear una nueva contraseña.";
        // Misma respuesta exista o no la cuenta.
        postJson("/auth/password/forgot", null, "{\"email\":\"nadie-" + UUID.randomUUID() + "@mail.com\"}")
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.message").value(ok));
        postJson("/auth/password/forgot", null, "{\"email\":\"" + c[0].toUpperCase() + "\"}")
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.message").value(ok));

        String code = SENT_CODES.get(c[0]);
        assertThat(code).matches("\\d{6}");
        String wrong = code.equals("000000") ? "111111" : "000000";

        postJson("/auth/password/reset", null, "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"recuperada-1\"}"
                .formatted(c[0], wrong)).andExpect(status().isBadRequest());
        MvcResult reset = postJson("/auth/password/reset", null,
                "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"recuperada-1\"}".formatted(c[0], code))
                .andExpect(status().isOk()).andReturn();
        String token = "Bearer " + field(reset.getResponse().getContentAsString(), "accessToken");
        mvc.perform(get("/auth/me").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/auth/me").header("Authorization", c[2])).andExpect(status().isUnauthorized());
        login(c[0], "recuperada-1");

        // El código ya se usó.
        postJson("/auth/password/reset", null, "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"otra-clave-2\"}"
                .formatted(c[0], code)).andExpect(status().isBadRequest());
    }

    @Test
    void aCodeIsInvalidatedAfterTooManyWrongAttempts() throws Exception {
        String[] c = client();
        postJson("/auth/password/forgot", null, "{\"email\":\"" + c[0] + "\"}").andExpect(status().isAccepted());
        String code = SENT_CODES.get(c[0]);
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            postJson("/auth/password/reset", null, "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"recuperada-1\"}"
                    .formatted(c[0], wrong)).andExpect(status().isBadRequest());
        }
        // Ni el código correcto sirve después de 5 intentos fallidos.
        postJson("/auth/password/reset", null, "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"recuperada-1\"}"
                .formatted(c[0], code)).andExpect(status().isBadRequest());
        login(c[0], "secreta123");
    }
}
