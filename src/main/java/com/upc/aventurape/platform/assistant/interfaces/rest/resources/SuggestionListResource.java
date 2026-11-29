package com.upc.aventurape.platform.assistant.interfaces.rest.resources;

import java.util.List;

/**
 * Lista de actividades sugeridas por la IA (recomendaciones o búsqueda inteligente).
 *
 * @param aiGenerated false cuando el resultado se calculó sin IA (Gemini no disponible)
 * @param message     frase para mostrar encima de los resultados
 */
public record SuggestionListResource(boolean aiGenerated, String message, List<SuggestionResource> items) {

    public record SuggestionResource(Long publicationId, String nameActivity, Integer cost, Integer timeDuration,
                                     Integer cantPeople, String image, Double averageRating, String reason) {
    }
}
