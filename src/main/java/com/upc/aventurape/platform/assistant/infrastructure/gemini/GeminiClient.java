package com.upc.aventurape.platform.assistant.infrastructure.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * Cliente mínimo de la API REST de Gemini (generateContent).
 * La clave se lee de la propiedad assistant.gemini.api-key y nunca sale del servidor.
 */
@Component
public class GeminiClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiClient.class);
    private static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";

    public record Turn(String role, String text) {
    }

    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final String apiKey;
    private final List<String> models;

    public GeminiClient(@Value("${assistant.gemini.api-key:}") String apiKey,
                        @Value("${assistant.gemini.model:gemini-3.8-flash}") String model,
                        @Value("${assistant.gemini.fallback-model:gemini-3.5-flash}") String fallbackModel) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(8_000);
        factory.setReadTimeout(30_000);
        this.restTemplate = new RestTemplate(factory);
        this.apiKey = apiKey;
        this.models = List.of(model, fallbackModel);
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * @param systemPrompt instrucciones del sistema
     * @param turns        conversación (roles "user" y "model"), el último turno debe ser del usuario
     * @return texto de la respuesta, o vacío si Gemini no devolvió contenido
     */
    public Optional<String> generate(String systemPrompt, List<Turn> turns) {
        return generate(systemPrompt, turns, false);
    }

    /**
     * Igual que {@link #generate(String, List)}, pero pide a Gemini que responda solo con JSON.
     * Lo usan las funciones de IA que necesitan datos estructurados (resúmenes, recomendaciones, búsqueda).
     */
    public Optional<String> generateJson(String systemPrompt, String userText) {
        return generate(systemPrompt, List.of(new Turn("user", userText)), true);
    }

    private Optional<String> generate(String systemPrompt, List<Turn> turns, boolean jsonOutput) {
        ObjectNode body = mapper.createObjectNode();

        body.putObject("systemInstruction").putArray("parts").addObject().put("text", systemPrompt);

        ArrayNode contents = body.putArray("contents");
        for (Turn turn : turns) {
            ObjectNode content = contents.addObject();
            content.put("role", turn.role());
            content.putArray("parts").addObject().put("text", turn.text());
        }

        ObjectNode config = body.putObject("generationConfig");
        config.put("temperature", 0.3);
        config.put("maxOutputTokens", 2048);
        if (jsonOutput) {
            config.put("responseMimeType", "application/json");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        GeminiUnavailableException last = null;
        for (String model : models) {
            try {
                return Optional.ofNullable(call(model, body.toString(), headers));
            } catch (RestClientResponseException e) {
                // no se registra el cuerpo completo para no filtrar datos; solo modelo y estado
                LOGGER.warn("Gemini ({}) respondió {}", model, e.getStatusCode().value());
                last = new GeminiUnavailableException("Gemini devolvió " + e.getStatusCode().value(), e);
            } catch (RuntimeException e) {
                LOGGER.warn("No se pudo contactar a Gemini ({}): {}", model, e.getMessage());
                last = new GeminiUnavailableException("No se pudo contactar a Gemini", e);
            }
        }
        throw last;
    }

    private String call(String model, String body, HttpHeaders headers) {
        JsonNode response = restTemplate.postForObject(
                ENDPOINT.formatted(model), new HttpEntity<>(body, headers), JsonNode.class);
        if (response == null) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        response.path("candidates").path(0).path("content").path("parts")
                .forEach(p -> text.append(p.path("text").asText("")));
        return text.toString().isBlank() ? null : text.toString().trim();
    }

    public static class GeminiUnavailableException extends RuntimeException {
        public GeminiUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
