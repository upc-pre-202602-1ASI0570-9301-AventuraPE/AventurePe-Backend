package com.upc.aventurape.platform.assistant.interfaces.rest;

import com.upc.aventurape.platform.assistant.application.internal.AiFeaturesService;
import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.DescriptionDraftRequestResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.DescriptionDraftResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.ReviewSummaryResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.SmartSearchRequestResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.SuggestionListResource;
import com.upc.aventurape.platform.iam.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Funciones de IA que aportan valor más allá del chat: resumen de reseñas, recomendaciones,
 * búsqueda en lenguaje natural y redactor de descripciones.
 */
@RestController
@RequestMapping(value = "/api/v1/assistant", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Assistant", description = "Asistente virtual de la plataforma")
public class AiFeaturesController {

    private final AiFeaturesService aiFeaturesService;

    public AiFeaturesController(AiFeaturesService aiFeaturesService) {
        this.aiFeaturesService = aiFeaturesService;
    }

    @Operation(summary = "Resumen con IA de las reseñas de una actividad")
    @GetMapping("/reviews-summary/{publicationId}")
    public ResponseEntity<ReviewSummaryResource> reviewsSummary(@PathVariable Long publicationId) {
        try {
            var s = aiFeaturesService.summarizeReviews(currentUserId(), publicationId);
            return ResponseEntity.ok(new ReviewSummaryResource(s.aiGenerated(), s.reviewCount(), s.averageRating(),
                    s.summary(), s.highlights(), s.concerns(), s.idealFor()));
        } catch (AiFeaturesService.PublicationNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @Operation(summary = "Recomendaciones personalizadas según favoritos y reseñas del usuario")
    @GetMapping("/recommendations")
    public ResponseEntity<SuggestionListResource> recommendations() {
        return ResponseEntity.ok(toResource(aiFeaturesService.recommend(currentUserId())));
    }

    @Operation(summary = "Búsqueda de actividades en lenguaje natural")
    @PostMapping("/search")
    public ResponseEntity<SuggestionListResource> search(@RequestBody(required = false) SmartSearchRequestResource request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            return ResponseEntity.badRequest().body(message("Escribe qué tipo de aventura buscas."));
        }
        if (request.query().length() > AiFeaturesService.MAX_QUERY_CHARS) {
            return ResponseEntity.badRequest().body(message("Tu búsqueda es muy larga. Resúmela en menos de "
                    + AiFeaturesService.MAX_QUERY_CHARS + " caracteres."));
        }
        try {
            return ResponseEntity.ok(toResource(aiFeaturesService.search(currentUserId(), request.query())));
        } catch (AiFeaturesService.RateLimitExceededException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(message("Estás buscando muy rápido. Espera unos segundos e inténtalo de nuevo."));
        }
    }

    @Operation(summary = "Redacta con IA la descripción de una actividad (emprendedores)")
    @PostMapping("/publication-description")
    public ResponseEntity<DescriptionDraftResource> publicationDescription(
            @RequestBody(required = false) DescriptionDraftRequestResource request) {
        if (!canPublish()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new DescriptionDraftResource(null, "Solo los emprendedores pueden usar el redactor."));
        }
        if (request == null || request.nameActivity() == null || request.nameActivity().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new DescriptionDraftResource(null, "Escribe primero el título de la actividad."));
        }
        if (request.notes() != null && request.notes().length() > AiFeaturesService.MAX_NOTES_CHARS) {
            return ResponseEntity.badRequest().body(new DescriptionDraftResource(null,
                    "Tus notas son muy largas. Resúmelas en menos de " + AiFeaturesService.MAX_NOTES_CHARS
                            + " caracteres."));
        }
        try {
            String description = aiFeaturesService.draftDescription(currentUserId(),
                    new AiFeaturesService.DescriptionRequest(request.nameActivity(), request.notes(),
                            request.timeDuration(), request.cantPeople(), request.cost()));
            return ResponseEntity.ok(new DescriptionDraftResource(description, null));
        } catch (AiFeaturesService.AiNotConfiguredException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new DescriptionDraftResource(null,
                    "El redactor con IA todavía no está configurado en el servidor."));
        } catch (AiFeaturesService.RateLimitExceededException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new DescriptionDraftResource(null,
                    "Estás pidiendo descripciones muy rápido. Espera unos segundos."));
        } catch (GeminiClient.GeminiUnavailableException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new DescriptionDraftResource(null,
                    "El servicio de IA no responde en este momento. Inténtalo de nuevo en un momento."));
        }
    }

    private static Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        return userId == null ? 0L : userId;
    }

    private static boolean canPublish() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ENTREPRENEUR") || a.equals("ROLE_ADMIN"));
    }

    private static SuggestionListResource message(String text) {
        return new SuggestionListResource(false, text, List.of());
    }

    private static SuggestionListResource toResource(AiFeaturesService.SuggestionResult result) {
        return new SuggestionListResource(result.aiGenerated(), result.message(), result.items().stream()
                .map(s -> new SuggestionListResource.SuggestionResource(s.publicationId(), s.name(), s.cost(),
                        s.timeDuration(), s.cantPeople(), s.image(), s.averageRating(), s.reason()))
                .toList());
    }
}
