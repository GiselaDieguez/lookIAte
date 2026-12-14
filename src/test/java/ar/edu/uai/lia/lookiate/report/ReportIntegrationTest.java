package ar.edu.uai.lia.lookiate.report;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reportes de gestión (REPORTES_VER). */
@SpringBootTest
@AutoConfigureMockMvc
class ReportIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private String admin() throws Exception {
        MvcResult r = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@lookiate.test\",\"password\":\"admin-de-prueba-123\"}"))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + token(r);
    }

    private String register(String email) throws Exception {
        MvcResult r = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreta123\",\"userName\":\"Caro\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn();
        return "Bearer " + token(r);
    }

    private static String token(MvcResult r) throws Exception {
        Matcher m = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(r.getResponse().getContentAsString());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void clientsCannotSeeReports() throws Exception {
        String client = register("rep-" + UUID.randomUUID() + "@mail.com");
        mvc.perform(get("/admin/reports/activity").header("Authorization", client)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports/usage").header("Authorization", client)).andExpect(status().isForbidden());
    }

    @Test
    void activityReportCountsLoginsPerDay() throws Exception {
        register("rep-" + UUID.randomUUID() + "@mail.com");
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@lookiate.test\",\"password\":\"mal\"}"))
                .andExpect(status().isUnauthorized());
        String admin = admin();

        mvc.perform(get("/admin/reports/activity").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days", hasSize(14)))
                .andExpect(jsonPath("$.totals.logins", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totals.failedLogins", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totals.registrations", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.days[13].logins", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.byModule[*].module", hasItem("SEGURIDAD")));

        String today = LocalDate.now(ReportService.ZONE).toString();
        mvc.perform(get("/admin/reports/activity").header("Authorization", admin)
                        .param("from", today).param("to", LocalDate.parse(today).minusDays(1).toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/reports/activity").header("Authorization", admin)
                        .param("from", "2026-01-01").param("to", "2026-12-31"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usageReportListsUsersAndExportsCsv() throws Exception {
        String email = "rep-" + UUID.randomUUID() + "@mail.com";
        register(email);
        String admin = admin();

        mvc.perform(get("/admin/reports/usage").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.users", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.users[?(@.email == '" + email + "')].plan").value("FREE"))
                .andExpect(jsonPath("$.users[?(@.email == '" + email + "')].garments").value(0))
                .andExpect(jsonPath("$.users[?(@.email == 'admin@lookiate.test')].lastLogin").isNotEmpty());

        byte[] csv = mvc.perform(get("/admin/reports/usage/csv").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".csv")))
                .andReturn().getResponse().getContentAsByteArray();
        String text = new String(csv, StandardCharsets.UTF_8);
        assertThat(text).startsWith("﻿Nombre;Email;Plan").contains(email + ";FREE;Sí");

        mvc.perform(get("/admin/bitacora").header("Authorization", admin).param("activity", "REPORTE_EXPORTADO"))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(1)));
    }

    @Test
    void csvCellsCannotInjectFormulas() {
        assertThat(ReportService.cell("=HYPERLINK(\"x\")")).isEqualTo("\"'=HYPERLINK(\"\"x\"\")\"");
        assertThat(ReportService.cell("Ana; Bea")).isEqualTo("\"Ana; Bea\"");
        assertThat(ReportService.cell(null)).isEmpty();
    }
}
