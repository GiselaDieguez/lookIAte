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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Casos de prueba documentados en el Anexo "Prueba del software" del Trabajo de Diploma.
 *
 * <ul>
 *   <li>Caja blanca (ruta básica) de PasswordService.resetWithCode: V(G) = 4, una prueba por ruta.</li>
 *   <li>Caja negra (partición equivalente y valores límite) de la longitud de la nueva contraseña
 *       en "Cambiar contraseña": válida de 8 a 72 caracteres.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordTestCasesTest {

    static final Map<String, String> SENT_CODES = new ConcurrentHashMap<>();
    static final String INVALID_CODE = "El código no es válido o venció. Pedí uno nuevo.";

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

    // ---------- Caja blanca: rutas independientes de resetWithCode ----------

    @Test
    void ruta1_emailSinCuentaActiva() throws Exception {
        reset("nadie-" + UUID.randomUUID() + "@mail.com", "123456", "nueva-clave-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_CODE));
    }

    @Test
    void ruta2_cuentaSinCodigoVigente() throws Exception {
        String[] c = client();
        reset(c[0], "123456", "nueva-clave-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_CODE));
        login(c[0], "secreta123").andExpect(status().isOk());
    }

    @Test
    void ruta3_codigoIncorrecto() throws Exception {
        String[] c = client();
        forgot(c[0]);
        String code = SENT_CODES.get(c[0]);
        String wrong = code.equals("000000") ? "111111" : "000000";
        reset(c[0], wrong, "nueva-clave-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_CODE));
        login(c[0], "secreta123").andExpect(status().isOk());
    }

    @Test
    void ruta4_codigoCorrecto() throws Exception {
        String[] c = client();
        forgot(c[0]);
        reset(c[0], SENT_CODES.get(c[0]), "nueva-clave-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        login(c[0], "nueva-clave-1").andExpect(status().isOk());
        login(c[0], "secreta123").andExpect(status().isUnauthorized());
    }

    // ---------- Caja negra: longitud de la nueva contraseña ----------

    @Test
    void longitud7_rechazada() throws Exception {
        change("a".repeat(7)).andExpect(status().isBadRequest());
    }

    @Test
    void longitud8_aceptada() throws Exception {
        change("a".repeat(8)).andExpect(status().isOk());
    }

    @Test
    void longitud72_aceptada() throws Exception {
        change("a".repeat(72)).andExpect(status().isOk());
    }

    @Test
    void longitud73_rechazada() throws Exception {
        change("a".repeat(73)).andExpect(status().isBadRequest());
    }

    // ---------- Ayudas ----------

    private ResultActions change(String newPassword) throws Exception {
        String[] c = client();
        return postJson("/auth/password/change", c[2],
                "{\"currentPassword\":\"secreta123\",\"newPassword\":\"%s\"}".formatted(newPassword));
    }

    private void forgot(String email) throws Exception {
        postJson("/auth/password/forgot", null, "{\"email\":\"" + email + "\"}").andExpect(status().isAccepted());
    }

    private ResultActions reset(String email, String code, String newPassword) throws Exception {
        return postJson("/auth/password/reset", null,
                "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"%s\"}".formatted(email, code, newPassword));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/auth/login", null, "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    private ResultActions postJson(String url, String token, String json) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            request.header("Authorization", token);
        }
        return mvc.perform(request);
    }

    /** {email, userId, token} de un cliente nuevo con contraseña "secreta123". */
    private String[] client() throws Exception {
        String email = "casos-" + UUID.randomUUID() + "@mail.com";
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
}
