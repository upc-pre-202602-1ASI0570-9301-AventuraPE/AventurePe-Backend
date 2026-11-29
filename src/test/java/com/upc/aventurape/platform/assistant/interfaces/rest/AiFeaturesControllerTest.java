package com.upc.aventurape.platform.assistant.interfaces.rest;

import com.upc.aventurape.platform.assistant.application.internal.AiFeaturesService;
import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.DescriptionDraftRequestResource;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.SmartSearchRequestResource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AiFeaturesController - endpoints de IA")
class AiFeaturesControllerTest {

    @Mock
    private AiFeaturesService service;

    private AiFeaturesController controller;

    @BeforeEach
    void setUp() {
        controller = new AiFeaturesController(service);
        loginAs("ROLE_ADVENTUROUS");
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String role) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("usuario", "n/a", role));
    }

    private AiFeaturesService.Suggestion suggestion(long id) {
        return new AiFeaturesService.Suggestion(id, "Kayak", 80, 120, 6, "img", 4.5, "Te va a gustar");
    }

    // ---------- resumen de reseñas ----------

    @Test
    @DisplayName("GET reviews-summary devuelve 200 con el resumen")
    void reviewsSummaryOk() {
        when(service.summarizeReviews(anyLong(), eq(5L))).thenReturn(new AiFeaturesService.ReviewSummary(
                true, 3, 4.3, "Muy buena", List.of("Guías"), List.of(), "Familias"));

        var response = controller.reviewsSummary(5L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Muy buena", response.getBody().summary());
        assertEquals(List.of("Guías"), response.getBody().highlights());
        assertEquals(3, response.getBody().reviewCount());
    }

    @Test
    @DisplayName("GET reviews-summary de una actividad inexistente devuelve 404")
    void reviewsSummaryNotFound() {
        when(service.summarizeReviews(anyLong(), eq(9L))).thenThrow(new AiFeaturesService.PublicationNotFoundException());

        assertEquals(HttpStatus.NOT_FOUND, controller.reviewsSummary(9L).getStatusCode());
    }

    // ---------- recomendaciones ----------

    @Test
    @DisplayName("GET recommendations devuelve las sugerencias con imagen y motivo")
    void recommendations() {
        when(service.recommend(anyLong())).thenReturn(
                new AiFeaturesService.SuggestionResult(true, "Para ti", List.of(suggestion(1))));

        var body = controller.recommendations().getBody();

        assertTrue(body.aiGenerated());
        assertEquals(1L, body.items().get(0).publicationId());
        assertEquals("Kayak", body.items().get(0).nameActivity());
        assertEquals("Te va a gustar", body.items().get(0).reason());
    }

    // ---------- búsqueda ----------

    @Test
    @DisplayName("POST search sin texto devuelve 400 y no consulta el servicio")
    void searchBlank() {
        var response = controller.search(new SmartSearchRequestResource("  "));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().items().isEmpty());
        verify(service, never()).search(anyLong(), anyString());
    }

    @Test
    @DisplayName("POST search con cuerpo vacío devuelve 400")
    void searchNullBody() {
        assertEquals(HttpStatus.BAD_REQUEST, controller.search(null).getStatusCode());
    }

    @Test
    @DisplayName("POST search demasiado largo devuelve 400")
    void searchTooLong() {
        var response = controller.search(new SmartSearchRequestResource("a".repeat(AiFeaturesService.MAX_QUERY_CHARS + 1)));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("POST search válido devuelve 200 con los resultados")
    void searchOk() {
        when(service.search(anyLong(), eq("kayak barato"))).thenReturn(
                new AiFeaturesService.SuggestionResult(true, "Buscas kayak", List.of(suggestion(1))));

        var response = controller.search(new SmartSearchRequestResource("kayak barato"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Buscas kayak", response.getBody().message());
        assertEquals(1, response.getBody().items().size());
    }

    @Test
    @DisplayName("POST search por encima del límite de uso devuelve 429")
    void searchRateLimited() {
        when(service.search(anyLong(), anyString())).thenThrow(new AiFeaturesService.RateLimitExceededException());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                controller.search(new SmartSearchRequestResource("kayak")).getStatusCode());
    }

    // ---------- redactor ----------

    private DescriptionDraftRequestResource draft(String name, String notes) {
        return new DescriptionDraftRequestResource(name, notes, 120, 6, 80);
    }

    @Test
    @DisplayName("POST publication-description como aventurero devuelve 403")
    void draftForbiddenForAdventurer() {
        var response = controller.publicationDescription(draft("Kayak", null));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(service, never()).draftDescription(anyLong(), any());
    }

    @Test
    @DisplayName("POST publication-description sin título devuelve 400")
    void draftWithoutName() {
        loginAs("ROLE_ENTREPRENEUR");

        assertEquals(HttpStatus.BAD_REQUEST, controller.publicationDescription(draft(" ", null)).getStatusCode());
    }

    @Test
    @DisplayName("POST publication-description con notas demasiado largas devuelve 400")
    void draftNotesTooLong() {
        loginAs("ROLE_ENTREPRENEUR");

        var response = controller.publicationDescription(
                draft("Kayak", "x".repeat(AiFeaturesService.MAX_NOTES_CHARS + 1)));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("POST publication-description como emprendedor devuelve 200 con el texto")
    void draftOk() {
        loginAs("ROLE_ENTREPRENEUR");
        when(service.draftDescription(anyLong(), any())).thenReturn("Rema por la bahía.");

        var response = controller.publicationDescription(draft("Kayak", "chaleco incluido"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Rema por la bahía.", response.getBody().description());
    }

    @Test
    @DisplayName("POST publication-description sin IA configurada devuelve 503 con mensaje")
    void draftNotConfigured() {
        loginAs("ROLE_ADMIN");
        when(service.draftDescription(anyLong(), any())).thenThrow(new AiFeaturesService.AiNotConfiguredException());

        var response = controller.publicationDescription(draft("Kayak", null));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody().message());
    }

    @Test
    @DisplayName("POST publication-description con Gemini caído devuelve 502")
    void draftGeminiDown() {
        loginAs("ROLE_ENTREPRENEUR");
        when(service.draftDescription(anyLong(), any()))
                .thenThrow(new GeminiClient.GeminiUnavailableException("caído", null));

        assertEquals(HttpStatus.BAD_GATEWAY, controller.publicationDescription(draft("Kayak", null)).getStatusCode());
    }

    @Test
    @DisplayName("POST publication-description por encima del límite de uso devuelve 429")
    void draftRateLimited() {
        loginAs("ROLE_ENTREPRENEUR");
        when(service.draftDescription(anyLong(), any())).thenThrow(new AiFeaturesService.RateLimitExceededException());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                controller.publicationDescription(draft("Kayak", null)).getStatusCode());
    }
}
