package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiateia.client.AIServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Errores de la API en un JSON simple para la app: {"status": 409, "message": "..."}.
 * Los mensajes están en español y se pueden mostrar tal cual al usuario.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException e) {
        HttpStatus status = HttpStatus.valueOf(e.getStatusCode().value());
        String message = e.getReason() != null ? e.getReason() : status.getReasonPhrase();
        return body(status, message);
    }

    /**
     * lookIAte-IA caída o con error (Gemini, remove.bg): CU-001 curso alternativo,
     * "la IA no pudo analizar la foto". 503 = reintentable.
     */
    @ExceptionHandler(AIServiceException.class)
    public ResponseEntity<Map<String, Object>> handleAi(AIServiceException e) {
        log.warn("Servicio de IA no disponible: {}", e.getMessage());
        return body(HttpStatus.SERVICE_UNAVAILABLE,
                "No pudimos analizar la prenda con la IA en este momento. Probá de nuevo en unos minutos.");
    }

    /** @Valid: junta los mensajes de cada campo ("El email no es válido. La contraseña debe..."). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .distinct()
                .collect(Collectors.joining(". "));
        return body(HttpStatus.BAD_REQUEST, message.isBlank() ? "Datos inválidos" : message);
    }

    private static ResponseEntity<Map<String, Object>> body(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }
}
