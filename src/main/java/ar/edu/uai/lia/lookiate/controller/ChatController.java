package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiateia.client.AIClient;
import ar.edu.uai.lia.lookiateia.dto.AIResponse;
import ar.edu.uai.lia.lookiateia.dto.SendMessageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/chat")
public class ChatController {

    private final AIClient aiClient;

    public ChatController(AIClient aiClient) {
        this.aiClient = aiClient;
    }

    @LogActivity(Activity.CONSULTA_ESTILISTA)

    @PostMapping("/message")
    public ResponseEntity<AIResponse> send(@RequestBody SendMessageRequest request) {
        return ResponseEntity.ok(aiClient.sendMessage(request));
    }
}
