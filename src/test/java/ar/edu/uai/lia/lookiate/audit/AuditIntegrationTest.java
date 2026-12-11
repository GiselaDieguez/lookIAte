package ar.edu.uai.lia.lookiate.audit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Auditoría: bitácora (T06a) y control de cambios del usuario (T06b). */
@SpringBootTest
@AutoConfigureMockMvc
class AuditIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + field(r.getResponse().getContentAsString(), "accessToken");
    }

    private String admin() throws Exception {
        return login("admin@lookiate.test", "admin-de-prueba-123");
    }

    /** {email, userId, token} de un cliente nuevo. */
    private String[] client() throws Exception {
        String email = "audit-" + UUID.randomUUID() + "@mail.com";
        MvcResult r = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Ana\"}".formatted(email)))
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
    void loginsLogoutsAndOperationsAreSearchableInTheBitacora() throws Exception {
        String[] c = client();
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"mal-escrita\"}".formatted(c[0])))
                .andExpect(status().isUnauthorized());
        String token = login(c[0], "secreta123");
        mvc.perform(patch("/user/" + c[1] + "/profile").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Ana María\",\"userLocation\":\"Rosario\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(post("/auth/logout").header("Authorization", token)).andExpect(status().isNoContent());

        String admin = admin();
        // Todo lo del usuario, de lo más nuevo a lo más viejo.
        mvc.perform(get("/admin/bitacora").param("user", c[0]).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.items[0].activity").value("LOGOUT"))
                .andExpect(jsonPath("$.items[1].activity").value("MODIFICACION_PERFIL"))
                .andExpect(jsonPath("$.items[1].detail").value("userId=" + c[1]))
                .andExpect(jsonPath("$.items[2].activity").value("LOGIN"))
                .andExpect(jsonPath("$.items[3].activity").value("LOGIN_FALLIDO"))
                .andExpect(jsonPath("$.items[3].criticality").value("ALTA"))
                .andExpect(jsonPath("$.items[4].activity").value("REGISTRO"));
        // Filtros combinados: usuario + criticidad + módulo + fecha.
        String today = java.time.LocalDate.now(AuditController.ZONE).toString();
        mvc.perform(get("/admin/bitacora").header("Authorization", admin)
                        .param("user", c[0]).param("criticality", "ALTA").param("module", "SEGURIDAD")
                        .param("from", today).param("to", today))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].activityDescription").value("Inicio de sesión fallido"));
        // El texto busca también en la descripción de la actividad.
        mvc.perform(get("/admin/bitacora").header("Authorization", admin)
                        .param("user", c[0]).param("text", "cierre de sesión"))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/admin/bitacora").header("Authorization", admin)
                        .param("from", "2000-01-01").param("to", "2000-01-02"))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void onlyAuditorsCanReadTheAuditAndOnlyUserAdminsCanRestore() throws Exception {
        String[] c = client();
        mvc.perform(get("/admin/bitacora").header("Authorization", c[2])).andExpect(status().isForbidden());
        mvc.perform(get("/admin/audit/users").header("Authorization", c[2])).andExpect(status().isForbidden());
        mvc.perform(post("/admin/audit/users/" + c[1] + "/versions/1/restore").header("Authorization", c[2]))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/bitacora/activities").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("LOGIN_FALLIDO")));
    }

    @Test
    void everyChangeOfAUserIsVersionedAndAPreviousStateCanBeRestored() throws Exception {
        String[] c = client();
        mvc.perform(patch("/user/" + c[1] + "/profile").header("Authorization", c[2])
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Ana Gómez\",\"userLocation\":\"Córdoba\"}"))
                .andExpect(status().is2xxSuccessful());
        String admin = admin();
        mvc.perform(patch("/admin/users/" + c[1] + "/active?value=false").header("Authorization", admin))
                .andExpect(status().isOk());

        mvc.perform(get("/admin/audit/users/" + c[1] + "/versions").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].version").value(3))
                .andExpect(jsonPath("$[0].operation").value("BAJA"))
                .andExpect(jsonPath("$[0].actorEmail").value("admin@lookiate.test"))
                .andExpect(jsonPath("$[0].changes[0].label").value("Activo"))
                .andExpect(jsonPath("$[0].changes[0].oldValue").value("Sí"))
                .andExpect(jsonPath("$[0].changes[0].newValue").value("No"))
                .andExpect(jsonPath("$[1].operation").value("MODIFICACION"))
                .andExpect(jsonPath("$[1].actorEmail").value(c[0]))
                .andExpect(jsonPath("$[1].changes[0].label").value("Nombre"))
                .andExpect(jsonPath("$[1].changes[0].oldValue").value("Ana"))
                .andExpect(jsonPath("$[1].changes[0].newValue").value("Ana Gómez"))
                .andExpect(jsonPath("$[2].operation").value("ALTA"))
                .andExpect(jsonPath("$[2].changes[*].oldValue", everyItem(nullValue())));

        // Volver a la versión 1: nombre original, sin ciudad y activa otra vez.
        mvc.perform(post("/admin/audit/users/" + c[1] + "/versions/1/restore").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(4))
                .andExpect(jsonPath("$.operation").value("RESTAURACION"));
        mvc.perform(get("/user/" + c[1]).header("Authorization", login(c[0], "secreta123")))
                .andExpect(jsonPath("$.userName").value("Ana"))
                .andExpect(jsonPath("$.userLocation").doesNotExist())
                .andExpect(jsonPath("$.isActive").value(true));
        // Ya está en ese estado.
        mvc.perform(post("/admin/audit/users/" + c[1] + "/versions/1/restore").header("Authorization", admin))
                .andExpect(status().isConflict());
        mvc.perform(get("/admin/bitacora").header("Authorization", admin)
                        .param("activity", "RESTAURACION_USUARIO").param("text", c[1]))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void thePasswordIsNeverStoredInTheHistory() throws Exception {
        String[] c = client();
        mvc.perform(post("/auth/password/change").header("Authorization", c[2])
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"secreta123\",\"newPassword\":\"otra-clave-99\"}"))
                .andExpect(status().isOk());
        MvcResult r = mvc.perform(get("/admin/audit/users/" + c[1] + "/versions").header("Authorization", admin()))
                .andExpect(jsonPath("$[0].changes[0].label").value("Contraseña"))
                .andExpect(jsonPath("$[0].changes[0].newValue").value("Versión 1"))
                .andReturn();
        assertThat(r.getResponse().getContentAsString()).doesNotContain("$2a$").doesNotContain("otra-clave-99");
    }

    @Test
    void anAdminCannotRestoreTheirOwnAccount() throws Exception {
        String admin = admin();
        String adminId = field(mvc.perform(get("/auth/me").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "userId");
        mvc.perform(post("/admin/audit/users/" + adminId + "/versions/1/restore").header("Authorization", admin))
                .andExpect(status().isConflict());
    }
}
