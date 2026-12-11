package ar.edu.uai.lia.lookiate.security;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Módulo de seguridad: grupos (Composite), permisos por área y ABM de usuarios. */
@SpringBootTest
@AutoConfigureMockMvc
class PermissionAdminIntegrationTest {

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

    /** {userId, token} de un cliente nuevo. */
    private String[] client() throws Exception {
        String email = "cliente-" + UUID.randomUUID() + "@mail.com";
        MvcResult r = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Cli\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn();
        String body = r.getResponse().getContentAsString();
        return new String[]{field(body, "userId"), "Bearer " + field(body, "accessToken")};
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertThat(m.find()).as("campo %s en %s", name, json).isTrue();
        return m.group(1);
    }

    @Test
    void aNewClientHasTheClientPermissionsButNoAdministration() throws Exception {
        String[] c = client();
        mvc.perform(get("/auth/me").header("Authorization", c[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileNames[0]").value("Cliente"))
                .andExpect(jsonPath("$.permissions").value(org.hamcrest.Matchers.hasItem("ARMARIO_GESTIONAR")));
        mvc.perform(get("/admin/users").header("Authorization", c[1])).andExpect(status().isForbidden());
        mvc.perform(get("/admin/permissions/tree").header("Authorization", c[1])).andExpect(status().isForbidden());
    }

    @Test
    void theAdministratorGroupContainsOtherGroups() throws Exception {
        mvc.perform(get("/admin/permissions/tree").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='grupo-administrador')].children[*].id")
                        .value(org.hamcrest.Matchers.hasItems("grupo-seguridad", "grupo-auditoria", "BACKUP_GESTIONAR")));
    }

    @Test
    void groupsCanBeCreatedNestedAndCyclesAreRejected() throws Exception {
        String admin = admin();
        MvcResult inner = mvc.perform(post("/admin/groups").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Moderación " + UUID.randomUUID() + "\",\"memberIds\":[\"REPORTES_VER\"]}"))
                .andExpect(status().isCreated()).andReturn();
        String innerId = field(inner.getResponse().getContentAsString(), "id");

        MvcResult outer = mvc.perform(post("/admin/groups").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Soporte " + UUID.randomUUID() + "\",\"memberIds\":[\"" + innerId + "\",\"BITACORA_VER\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.children.length()").value(2))
                .andReturn();
        String outerId = field(outer.getResponse().getContentAsString(), "id");

        mvc.perform(put("/admin/groups/" + innerId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Moderación ciclo\",\"memberIds\":[\"" + outerId + "\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("ciclo")));

        mvc.perform(delete("/admin/groups/" + outerId).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/admin/groups/grupo-cliente").header("Authorization", admin))
                .andExpect(status().isConflict());
    }

    @Test
    void removingAPermissionFromAUserBlocksThatArea() throws Exception {
        String admin = admin();
        String[] c = client();
        mvc.perform(get("/garment/user/" + c[0]).header("Authorization", c[1])).andExpect(status().isOk());

        // Solo puede explorar y editar su perfil: sin ARMARIO_GESTIONAR.
        mvc.perform(put("/admin/users/" + c[0] + "/profiles").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profileIds\":[\"EXPLORAR_INTERACTUAR\",\"PERFIL_GESTIONAR\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions.length()").value(2));

        mvc.perform(get("/garment/user/" + c[0]).header("Authorization", c[1])).andExpect(status().isForbidden());
        mvc.perform(get("/user/" + c[0]).header("Authorization", c[1])).andExpect(status().isOk());
    }

    @Test
    void theAdministratorCreatesDeactivatesAndReactivatesUsers() throws Exception {
        String admin = admin();
        String email = "nuevo-" + UUID.randomUUID() + "@mail.com";
        MvcResult created = mvc.perform(post("/admin/users").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"clave-inicial-1\",\"userName\":\"Nuevo\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profileNames[0]").value("Cliente"))
                .andReturn();
        String userId = field(created.getResponse().getContentAsString(), "userId");
        String token = login(email, "clave-inicial-1");

        mvc.perform(patch("/admin/users/" + userId + "/active?value=false").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());

        mvc.perform(patch("/admin/users/" + userId + "/active?value=true").header("Authorization", admin))
                .andExpect(status().isOk());
        mvc.perform(get("/auth/me").header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void theAdministratorCannotLockThemselvesOut() throws Exception {
        String admin = admin();
        String adminId = field(mvc.perform(get("/auth/me").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "userId");
        mvc.perform(put("/admin/users/" + adminId + "/profiles").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"profileIds\":[\"grupo-cliente\"]}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/admin/users/" + adminId + "/active?value=false").header("Authorization", admin))
                .andExpect(status().isConflict());
    }
}
