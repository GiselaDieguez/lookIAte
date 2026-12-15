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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fase 6.6: la seguridad funcionando de punta a punta (H2 en memoria). */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    /** Registra un usuario nuevo y devuelve {userId, token}. */
    private String[] register() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@mail.com";
        MvcResult result = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"secreta123","userName":"Gise","userLocation":"Rosario"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return new String[]{field(body, "userId"), field(body, "accessToken"), email};
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertThat(m.find()).as("campo %s en %s", name, json).isTrue();
        return m.group(1);
    }

    @Test
    void protectedEndpointWithoutTokenIs401() throws Exception {
        mvc.perform(get("/user/cualquiera")).andExpect(status().isUnauthorized());
    }

    /** Los usan Render y la app antes de iniciar sesión. */
    @Test
    void healthAndWakeArePublic() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(get("/wake")).andExpect(status().isOk());
    }

    @Test
    void invalidTokenIs401() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", "Bearer no-es-un-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginAndUseTheToken() throws Exception {
        String[] user = register();

        MvcResult login = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\"}".formatted(user[2])))
                .andExpect(status().isOk())
                .andReturn();
        String token = field(login.getResponse().getContentAsString(), "accessToken");

        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/user/" + user[0]).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void passwordHashIsNeverReturned() throws Exception {
        String[] user = register();

        String me = mvc.perform(get("/auth/me").header("Authorization", "Bearer " + user[1]))
                .andReturn().getResponse().getContentAsString();

        assertThat(me).doesNotContain("passwordHash").doesNotContain("secreta123");
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        String[] user = register();

        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"incorrecta\"}".formatted(user[2])))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anotherUsersDataIs403() throws Exception {
        String[] alice = register();
        String[] bob = register();

        mvc.perform(get("/user/" + bob[0]).header("Authorization", "Bearer " + alice[1]))
                .andExpect(status().isForbidden());
        mvc.perform(get("/garment/user/" + bob[0]).header("Authorization", "Bearer " + alice[1]))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicatedEmailIs409() throws Exception {
        String[] user = register();

        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Otra\"}"
                                .formatted(user[2])))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRegisterDataIs400() throws Exception {
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no-es-email\",\"password\":\"corta\",\"userName\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void corsPreflightFromLocalWebAppIsAllowed() throws Exception {
        mvc.perform(options("/auth/login")
                        .header("Origin", "http://localhost:8099")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8099"));
    }

    @Test
    void errorMessageReachesTheClient() throws Exception {
        String[] user = register();

        String body = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Otra\"}"
                                .formatted(user[2])))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("Ya existe una cuenta con ese email");
    }

    @Test
    void publicOutfitsDoNotNeedToken() throws Exception {
        mvc.perform(get("/outfit/public")).andExpect(status().isOk());
    }
}
