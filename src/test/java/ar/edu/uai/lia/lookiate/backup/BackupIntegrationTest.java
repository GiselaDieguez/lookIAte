package ar.edu.uai.lia.lookiate.backup;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Resguardo y restauración (T07). */
@SpringBootTest
@AutoConfigureMockMvc
class BackupIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Value("${app.backup.dir}")
    private String backupDir;

    private String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + field(r.getResponse().getContentAsString(), "accessToken");
    }

    private String admin() throws Exception {
        return login("admin@lookiate.test", "admin-de-prueba-123");
    }

    private String register(String email) throws Exception {
        MvcResult r = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Bea\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn();
        return "Bearer " + field(r.getResponse().getContentAsString(), "accessToken");
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertThat(m.find()).as("campo %s en %s", name, json).isTrue();
        return m.group(1);
    }

    /** {id, fileName} de un backup manual nuevo. */
    private String[] createBackup(String admin) throws Exception {
        String body = mvc.perform(post("/admin/backups").header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("MANUAL"))
                .andExpect(jsonPath("$.fileAvailable").value(true))
                .andReturn().getResponse().getContentAsString();
        return new String[]{field(body, "id"), field(body, "fileName")};
    }

    @Test
    void onlyBackupManagersCanUseIt() throws Exception {
        String client = register("backup-" + UUID.randomUUID() + "@mail.com");
        mvc.perform(get("/admin/backups").header("Authorization", client)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/backups").header("Authorization", client)).andExpect(status().isForbidden());
    }

    @Test
    void restoringABackupBringsBackTheDataAsItWas() throws Exception {
        String admin = admin();
        String[] backup = createBackup(admin);
        mvc.perform(post("/admin/backups/" + backup[0] + "/verify").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.tables[*].table", hasItem("users")));

        // Un usuario creado después del backup desaparece al restaurar.
        String email = "despues-" + UUID.randomUUID() + "@mail.com";
        register(email);
        mvc.perform(post("/admin/backups/" + backup[0] + "/restore").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\"}".formatted(email)))
                .andExpect(status().isUnauthorized());

        // Antes de restaurar se guardó el estado anterior; la bitácora no se pisa.
        mvc.perform(get("/admin/backups").header("Authorization", admin))
                .andExpect(jsonPath("$[0].type").value("PRE_RESTAURACION"))
                .andExpect(jsonPath("$[?(@.id == '" + backup[0] + "')].lastRestoredBy")
                        .value("admin@lookiate.test"));
        mvc.perform(get("/admin/bitacora").header("Authorization", admin)
                        .param("activity", "BACKUP_RESTAURADO").param("text", backup[1]))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/admin/bitacora").header("Authorization", admin).param("user", email))
                .andExpect(jsonPath("$.items[*].activity", hasItem("REGISTRO")));
    }

    @Test
    void aModifiedFileIsDetectedAndCannotBeRestored() throws Exception {
        String admin = admin();
        String[] backup = createBackup(admin);
        Files.write(Path.of(backupDir, backup[1]), new byte[]{1, 2, 3}, StandardOpenOption.APPEND);

        mvc.perform(post("/admin/backups/" + backup[0] + "/verify").header("Authorization", admin))
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("El archivo fue modificado o está dañado (el hash no coincide)"));
        mvc.perform(post("/admin/backups/" + backup[0] + "/restore").header("Authorization", admin))
                .andExpect(status().isConflict());
        mvc.perform(delete("/admin/backups/" + backup[0]).header("Authorization", admin))
                .andExpect(status().isNoContent());
        assertThat(Path.of(backupDir, backup[1])).doesNotExist();
    }

    @Test
    void aDownloadedBackupCanBeUploadedAgain() throws Exception {
        String admin = admin();
        String[] backup = createBackup(admin);
        byte[] zip = mvc.perform(get("/admin/backups/" + backup[0] + "/download").header("Authorization", admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        mvc.perform(multipart("/admin/backups/upload")
                        .file(new MockMultipartFile("file", "copia.zip", "application/zip", zip))
                        .header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("IMPORTADO"))
                .andExpect(jsonPath("$.lastVerificationOk").value(true));
        mvc.perform(multipart("/admin/backups/upload")
                        .file(new MockMultipartFile("file", "otro.zip", "application/zip", "no es un zip".getBytes()))
                        .header("Authorization", admin))
                .andExpect(status().isBadRequest());
    }
}
