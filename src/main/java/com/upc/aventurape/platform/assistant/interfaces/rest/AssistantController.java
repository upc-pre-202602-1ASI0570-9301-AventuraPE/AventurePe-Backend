package com.upc.aventurape.platform.assistant.interfaces.rest;

import com.upc.aventurape.platform.assistant.application.internal.AssistantService;
import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.ChatRequestResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.ChatResponseResource;
import com.upc.aventurape.platform.iam.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/assistant", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Assistant", description = "Asistente virtual de la plataforma")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponseResource> chat(@RequestBody ChatRequestResource request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            return ResponseEntity.badRequest().body(new ChatResponseResource("Escribe tu pregunta para poder ayudarte."));
        }
        if (request.message().length() > AssistantService.MAX_MESSAGE_CHARS) {
            return ResponseEntity.badRequest().body(new ChatResponseResource(
                    "Tu mensaje es muy largo. Intenta resumirlo en menos de "
                            + AssistantService.MAX_MESSAGE_CHARS + " caracteres."));
        }
        if (!assistantService.isConfigured()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ChatResponseResource(
                    "El asistente todavía no está configurado en el servidor."));
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = SecurityUtils.getCurrentUserId();
        List<String> authorities = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority()).collect(Collectors.toList());

        List<AssistantService.HistoryItem> history = request.history() == null ? List.of()
                : request.history().stream()
                .filter(h -> h != null && h.text() != null)
                .map(h -> new AssistantService.HistoryItem(h.role(), h.text()))
                .toList();

        try {
            String reply = assistantService.reply(
                    userId == null ? 0L : userId, authorities, request.page(), request.message(), history);
            return ResponseEntity.ok(new ChatResponseResource(reply));
        } catch (AssistantService.RateLimitExceededException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new ChatResponseResource(
                    "Estás enviando mensajes muy rápido. Espera unos segundos e inténtalo de nuevo."));
        } catch (GeminiClient.GeminiUnavailableException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ChatResponseResource(
                    "Mi servicio de IA no responde en este momento. Inténtalo de nuevo en un momento."));
        }
    }
}
