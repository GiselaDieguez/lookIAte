package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiateia.client.AIServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void aiDownIs503WithClearMessage() {
        ResponseEntity<Map<String, Object>> response =
                handler.handleAi(new AIServiceException("IA inaccesible en generateTags"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).containsEntry("status", 503);
        assertThat((String) response.getBody().get("message")).contains("No pudimos analizar la prenda");
    }

    @Test
    void responseStatusKeepsTheReason() {
        ResponseEntity<Map<String, Object>> response = handler.handleStatus(
                new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese email"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).containsEntry("message", "Ya existe una cuenta con ese email");
    }
}
