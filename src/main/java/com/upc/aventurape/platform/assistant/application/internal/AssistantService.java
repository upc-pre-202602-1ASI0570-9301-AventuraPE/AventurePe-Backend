package com.upc.aventurape.platform.assistant.application.internal;

import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAllPublicationsQuery;
import com.upc.aventurape.platform.publication.domain.services.PublicationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AssistantService {

    public static final int MAX_MESSAGE_CHARS = 500;
    private static final int MAX_HISTORY_TURNS = 10;
    private static final int MAX_CATALOG_ITEMS = 40;
    private static final int MAX_REQUESTS_PER_MINUTE = 15;

    public record HistoryItem(String role, String text) {
    }

    public static class RateLimitExceededException extends RuntimeException {
    }

    private final GeminiClient geminiClient;
    private final PublicationQueryService publicationQueryService;
    private final Map<Long, List<Long>> requestsByUser = new ConcurrentHashMap<>();

    public AssistantService(GeminiClient geminiClient, PublicationQueryService publicationQueryService) {
        this.geminiClient = geminiClient;
        this.publicationQueryService = publicationQueryService;
    }

    public boolean isConfigured() {
        return geminiClient.isConfigured();
    }

    @Transactional(readOnly = true)
    public String reply(Long userId, Collection<String> authorities, String currentPage,
                        String message, List<HistoryItem> history) {
        checkRateLimit(userId);

        List<GeminiClient.Turn> turns = new ArrayList<>();
        int from = Math.max(0, history.size() - MAX_HISTORY_TURNS);
        for (HistoryItem item : history.subList(from, history.size())) {
            String role = "model".equals(item.role()) ? "model" : "user";
            String text = truncate(item.text(), MAX_MESSAGE_CHARS * 4);
            if (!text.isBlank()) {
                turns.add(new GeminiClient.Turn(role, text));
            }
        }
        // Gemini exige que la conversación empiece con un turno del usuario
        while (!turns.isEmpty() && !"user".equals(turns.get(0).role())) {
            turns.remove(0);
        }
        turns.add(new GeminiClient.Turn("user", truncate(message, MAX_MESSAGE_CHARS)));

        String systemPrompt = PlatformKnowledge.SYSTEM_PROMPT
                + "\n# CONTEXTO DE ESTA CONVERSACIÓN\n"
                + "- Rol del usuario actual: " + describeRole(authorities) + "\n"
                + "- Pantalla donde está ahora: " + sanitizePath(currentPage) + "\n"
                + "\n# CATÁLOGO ACTUAL DE ACTIVIDADES (datos reales de la plataforma)\n"
                + buildCatalog();

        return geminiClient.generate(systemPrompt, turns)
                .orElse("No pude generar una respuesta en este momento. ¿Puedes intentarlo de nuevo?");
    }

    private String buildCatalog() {
        List<Publication> publications = publicationQueryService.handle(new GetAllPublicationsQuery());
        if (publications.isEmpty()) {
            return "(todavía no hay actividades publicadas)";
        }
        StringBuilder sb = new StringBuilder();
        publications.stream().limit(MAX_CATALOG_ITEMS).forEach(p -> {
            var adventure = p.getAdventure();
            if (adventure == null) {
                return;
            }
            double rating = 0;
            int reviews = 0;
            try {
                rating = p.getAverageRating();
                reviews = p.getComments().size();
            } catch (RuntimeException ignored) {
                // sin reseñas disponibles
            }
            sb.append("- ID ").append(p.getId())
                    .append(" | ").append(adventure.getNameActivity())
                    .append(" | S/ ").append(p.getCost())
                    .append(" | ").append(adventure.getTimeDuration()).append(" min")
                    .append(" | cupos: ").append(adventure.getCantPeople())
                    .append(reviews > 0
                            ? String.format(Locale.ROOT, " | calificación %.1f/5 (%d reseñas)", rating, reviews)
                            : " | sin reseñas aún")
                    .append(" | ").append(truncate(adventure.getDescription(), 180))
                    .append("\n");
        });
        return sb.toString();
    }

    private void checkRateLimit(Long userId) {
        long now = System.currentTimeMillis();
        List<Long> timestamps = requestsByUser.computeIfAbsent(userId, id -> new ArrayList<>());
        synchronized (timestamps) {
            timestamps.removeIf(t -> now - t > 60_000);
            if (timestamps.size() >= MAX_REQUESTS_PER_MINUTE) {
                throw new RateLimitExceededException();
            }
            timestamps.add(now);
        }
    }

    private static String describeRole(Collection<String> authorities) {
        if (authorities.contains("ROLE_ADMIN")) {
            return "Administrador";
        }
        if (authorities.contains("ROLE_ENTREPRENEUR")) {
            return "Emprendedor";
        }
        return "Aventurero";
    }

    private static String sanitizePath(String path) {
        if (path == null || !path.matches("/[A-Za-z0-9/_\\-]{0,80}")) {
            return "desconocida";
        }
        return path;
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        String trimmed = text.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
