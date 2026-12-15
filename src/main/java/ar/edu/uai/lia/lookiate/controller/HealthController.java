package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.service.AiWaker;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final AiWaker aiWaker;

    public HealthController(AiWaker aiWaker) {
        this.aiWaker = aiWaker;
    }

    /** Lo consulta Render cada pocos segundos: no despierta a la IA para no gastar horas gratis. */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** Lo llama la app al abrirse: responde cuando la API ya arrancó y despierta a la IA. */
    @GetMapping("/wake")
    public Map<String, String> wake() {
        aiWaker.wake();
        return Map.of("status", "ok");
    }
}
