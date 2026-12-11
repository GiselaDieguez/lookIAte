package ar.edu.uai.lia.lookiate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CU-001 / CU-004 de punta a punta con la base H2 y la IA simulada del perfil "local":
 * las etiquetas de la IA quedan guardadas con la prenda y se pueden corregir.
 * (Antes las etiquetas se guardaban sin garment_id y la prenda volvía sin tags.)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class GarmentFlowIntegrationTest {

    private static final String PNG =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

    @Autowired
    private MockMvc mvc;

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertThat(m.find()).as("campo %s", name).isTrue();
        return m.group(1);
    }

    @Test
    void aiTagsAreSavedWithTheGarmentAndCanBeEdited() throws Exception {
        String auth = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s@mail.com\",\"password\":\"secreta123\",\"userName\":\"Gise\"}"
                                .formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + field(auth, "accessToken");
        String userId = field(auth, "userId");

        String created = mvc.perform(post("/garment")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"garmentImg\":\"" + PNG + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String garmentId = field(created, "garmentId");

        mvc.perform(get("/garment/user/" + userId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tags.length()").value(3));

        mvc.perform(patch("/garment/" + garmentId + "/update-tags")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"tagType\":\"tipo de prenda\",\"tagValue\":\"remera\"},"
                                + "{\"tagType\":\"color\",\"tagValue\":\"verde\"}]"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/garment/" + garmentId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andExpect(jsonPath("$.tags[?(@.tagValue == 'verde')]").exists());
    }

    /**
     * CU-002 → CU-003 → CU-006 → CU-007: generar, guardar público, listar en Mis outfits
     * y en Explorar con sus prendas. (Antes el listado daba 500 por LazyInitializationException.)
     */
    @Test
    void generatedOutfitCanBeSavedAndListedWithItsGarments() throws Exception {
        String auth = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s@mail.com\",\"password\":\"secreta123\",\"userName\":\"Gise\"}"
                                .formatted(UUID.randomUUID())))
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + field(auth, "accessToken");
        String userId = field(auth, "userId");
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/garment")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"garmentImg\":\"" + PNG + "\"}"))
                    .andExpect(status().isOk());
        }

        String generated = mvc.perform(post("/outfit/generate")
                        .header("Authorization", token)
                        .param("userId", userId)
                        .param("context", "cena con amigas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outfit.garments.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        Matcher ids = Pattern.compile("\"garmentId\"\\s*:\\s*\"([^\"]+)\"").matcher(generated);
        StringBuilder garmentIds = new StringBuilder();
        while (ids.find()) {
            garmentIds.append(garmentIds.isEmpty() ? "" : ",").append('"').append(ids.group(1)).append('"');
        }

        mvc.perform(post("/outfit")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"garmentIds\":[" + garmentIds + "],\"occasion\":\"Cena\",\"visibility\":true}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/outfit/user/" + userId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].garments.length()").value(3))
                .andExpect(jsonPath("$[0].garments[0].tags.length()").value(3));
        mvc.perform(get("/outfit/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.occasion == 'Cena')].garments.length()").value(3));
    }

    /** Perfil: editar nombre y ciudad, y pasarse a Premium (solo habilitado en la demo local). */
    @Test
    void profileCanBeEditedAndUpgradedInTheLocalDemo() throws Exception {
        String auth = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s@mail.com\",\"password\":\"secreta123\",\"userName\":\"Gise\"}"
                                .formatted(UUID.randomUUID())))
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + field(auth, "accessToken");
        String userId = field(auth, "userId");

        mvc.perform(patch("/user/" + userId + "/profile")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\" \",\"userLocation\":\"Rosario\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/user/" + userId + "/profile")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Gisela\",\"userLocation\":\"Rosario\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/user/" + userId + "/subscription")
                        .header("Authorization", token)
                        .param("newType", "PREMIUM"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/auth/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("Gisela"))
                .andExpect(jsonPath("$.userLocation").value("Rosario"))
                .andExpect(jsonPath("$.subscriptionType").value("PREMIUM"));
    }
}
