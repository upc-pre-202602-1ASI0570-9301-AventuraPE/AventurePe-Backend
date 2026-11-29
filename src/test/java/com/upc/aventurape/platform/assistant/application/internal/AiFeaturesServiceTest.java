package com.upc.aventurape.platform.assistant.application.internal;

import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.entities.Adventure;
import com.upc.aventurape.platform.publication.domain.model.entities.Comment;
import com.upc.aventurape.platform.publication.domain.model.entities.Favorite;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAllPublicationsQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetFavoritePublicationByProfileIdQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetPublicationByIdQuery;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.EntrepreneurId;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.ProfileId;
import com.upc.aventurape.platform.publication.domain.services.FavoritePublicationQueryService;
import com.upc.aventurape.platform.publication.domain.services.PublicationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AiFeaturesService - funciones de IA más allá del chat")
class AiFeaturesServiceTest {

    private static final long USER_ID = 7L;

    @Mock
    private GeminiClient geminiClient;
    @Mock
    private PublicationQueryService publicationQueryService;
    @Mock
    private FavoritePublicationQueryService favoriteQueryService;

    private AiFeaturesService service;
    private final AtomicLong commentIds = new AtomicLong(1);

    @BeforeEach
    void setUp() {
        service = new AiFeaturesService(geminiClient, publicationQueryService, favoriteQueryService);
        when(favoriteQueryService.handle(any(GetFavoritePublicationByProfileIdQuery.class))).thenReturn(List.of());
    }

    private Publication publication(long id, String name, String description, int cost) {
        var publication = new Publication(new EntrepreneurId(2L),
                new Adventure(name, description, 8, 120), cost, "img-" + id);
        publication.setId(id);
        return publication;
    }

    private Comment review(Publication publication, String content, int rating, long authorId) {
        var comment = new Comment(publication, content, (short) rating);
        ReflectionTestUtils.setField(comment, "id", commentIds.getAndIncrement());
        ReflectionTestUtils.setField(comment, "adventureId", authorId);
        publication.addComment(comment);
        return comment;
    }

    private void catalog(Publication... publications) {
        when(publicationQueryService.handle(any(GetAllPublicationsQuery.class))).thenReturn(List.of(publications));
    }

    private void found(Publication publication) {
        when(publicationQueryService.handle(any(GetPublicationByIdQuery.class))).thenReturn(Optional.of(publication));
    }

    private void geminiJson(String json) {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateJson(anyString(), anyString())).thenReturn(Optional.of(json));
    }

    private String capturedUserPrompt() {
        var prompt = ArgumentCaptor.forClass(String.class);
        verify(geminiClient).generateJson(anyString(), prompt.capture());
        return prompt.getValue();
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Resumen de reseñas")
    class ReviewSummary {

        @Test
        @DisplayName("sin reseñas invita a escribir la primera y no llama a la IA")
        void noReviews() {
            found(publication(1, "Rafting", "Rápidos", 120));

            var summary = service.summarizeReviews(USER_ID, 1L);

            assertEquals(0, summary.reviewCount());
            assertFalse(summary.aiGenerated());
            assertTrue(summary.summary().contains("aún no tiene reseñas"));
            verify(geminiClient, never()).generateJson(anyString(), anyString());
        }

        @Test
        @DisplayName("si la actividad no existe lanza PublicationNotFoundException")
        void notFound() {
            when(publicationQueryService.handle(any(GetPublicationByIdQuery.class))).thenReturn(Optional.empty());

            assertThrows(AiFeaturesService.PublicationNotFoundException.class,
                    () -> service.summarizeReviews(USER_ID, 99L));
        }

        @Test
        @DisplayName("sin Gemini configurado devuelve el promedio real sin IA")
        void fallbackWithoutGemini() {
            var p = publication(1, "Rafting", "Rápidos", 120);
            review(p, "Increíble", 5, 3L);
            review(p, "Bueno", 4, 4L);
            found(p);

            var summary = service.summarizeReviews(USER_ID, 1L);

            assertFalse(summary.aiGenerated());
            assertEquals(2, summary.reviewCount());
            assertEquals(4.5, summary.averageRating());
            assertTrue(summary.summary().contains("4.5/5 en 2 reseñas"));
        }

        @Test
        @DisplayName("con Gemini devuelve resumen, puntos fuertes, advertencias y para quién es")
        void aiSummary() {
            var p = publication(1, "Rafting", "Rápidos", 120);
            review(p, "Los guías muy atentos", 5, 3L);
            review(p, "El bus llegó tarde", 3, 4L);
            found(p);
            geminiJson("""
                    {"summary":"Gran experiencia con guías atentos.",
                     "highlights":["Guías atentos","Paisaje","Seguridad","Sobra"],
                     "concerns":["Puntualidad del transporte"],
                     "idealFor":"Grupos de amigos"}""");

            var summary = service.summarizeReviews(USER_ID, 1L);

            assertTrue(summary.aiGenerated());
            assertEquals("Gran experiencia con guías atentos.", summary.summary());
            assertEquals(3, summary.highlights().size(), "máximo 3 puntos fuertes");
            assertEquals(List.of("Puntualidad del transporte"), summary.concerns());
            assertEquals("Grupos de amigos", summary.idealFor());
            String prompt = capturedUserPrompt();
            assertTrue(prompt.contains("(5/5) Los guías muy atentos"));
            assertTrue(prompt.contains("(3/5) El bus llegó tarde"));
        }

        @Test
        @DisplayName("acepta JSON envuelto en bloque de código markdown")
        void fencedJson() {
            var p = publication(1, "Rafting", "Rápidos", 120);
            review(p, "Genial", 5, 3L);
            found(p);
            geminiJson("```json\n{\"summary\":\"Muy recomendada\",\"highlights\":[],\"concerns\":[],\"idealFor\":\"\"}\n```");

            var summary = service.summarizeReviews(USER_ID, 1L);

            assertTrue(summary.aiGenerated());
            assertEquals("Muy recomendada", summary.summary());
            assertNull(summary.idealFor());
        }

        @Test
        @DisplayName("reutiliza el resumen mientras las reseñas no cambien y lo regenera al llegar una nueva")
        void cacheInvalidatedByNewReview() {
            var p = publication(1, "Rafting", "Rápidos", 120);
            review(p, "Genial", 5, 3L);
            found(p);
            geminiJson("{\"summary\":\"Muy recomendada\"}");

            service.summarizeReviews(USER_ID, 1L);
            service.summarizeReviews(USER_ID, 1L);
            verify(geminiClient, times(1)).generateJson(anyString(), anyString());

            review(p, "Regular", 3, 4L);
            service.summarizeReviews(USER_ID, 1L);
            verify(geminiClient, times(2)).generateJson(anyString(), anyString());
        }

        @Test
        @DisplayName("si Gemini falla o responde basura, usa el resumen sin IA en vez de romper")
        void fallbackOnFailure() {
            var p = publication(1, "Rafting", "Rápidos", 120);
            review(p, "Genial", 5, 3L);
            found(p);
            when(geminiClient.isConfigured()).thenReturn(true);
            when(geminiClient.generateJson(anyString(), anyString()))
                    .thenThrow(new GeminiClient.GeminiUnavailableException("caído", null))
                    .thenReturn(Optional.of("esto no es json"));

            assertFalse(service.summarizeReviews(USER_ID, 1L).aiGenerated());
            assertFalse(service.summarizeReviews(USER_ID, 1L).aiGenerated());
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Recomendaciones personalizadas")
    class Recommendations {

        @Test
        @DisplayName("sin actividades publicadas lo dice y no llama a la IA")
        void emptyCatalog() {
            catalog();

            var result = service.recommend(USER_ID);

            assertTrue(result.items().isEmpty());
            verify(geminiClient, never()).generateJson(anyString(), anyString());
        }

        @Test
        @DisplayName("sin favoritos ni reseñas muestra las mejor valoradas sin gastar IA")
        void popularWhenNoProfile() {
            var low = publication(1, "Camping", "Noche", 50);
            review(low, "Frío", 2, 3L);
            var high = publication(2, "Parapente", "Vuelo", 200);
            review(high, "Increíble", 5, 3L);
            var fresh = publication(3, "Surf", "Olas", 90);
            catalog(low, high, fresh);
            when(geminiClient.isConfigured()).thenReturn(true);

            var result = service.recommend(USER_ID);

            assertFalse(result.aiGenerated());
            assertEquals(List.of(2L, 1L, 3L), result.items().stream().map(AiFeaturesService.Suggestion::publicationId).toList());
            assertTrue(result.message().contains("Favoritos"));
            verify(geminiClient, never()).generateJson(anyString(), anyString());
        }

        @Test
        @DisplayName("con favoritos usa la IA, excluye lo ya guardado y descarta IDs inventados o repetidos")
        void aiRecommendations() {
            var kayak = publication(1, "Kayak", "Lago", 80);
            var rafting = publication(2, "Rafting", "Río", 120);
            var surf = publication(3, "Surf", "Olas", 90);
            catalog(kayak, rafting, surf);
            when(favoriteQueryService.handle(any(GetFavoritePublicationByProfileIdQuery.class)))
                    .thenReturn(List.of(new Favorite(new ProfileId(USER_ID), kayak)));
            geminiJson("""
                    {"items":[{"id":2,"reason":"Porque te gustó el kayak"},{"id":999,"reason":"inventado"},
                              {"id":1,"reason":"ya es favorito"},{"id":2,"reason":"repetido"},
                              {"id":3,"reason":"Agua y aventura"}]}""");

            var result = service.recommend(USER_ID);

            assertTrue(result.aiGenerated());
            assertEquals(List.of(2L, 3L), result.items().stream().map(AiFeaturesService.Suggestion::publicationId).toList());
            assertEquals("Porque te gustó el kayak", result.items().get(0).reason());
            assertEquals("img-2", result.items().get(0).image());
            String prompt = capturedUserPrompt();
            assertTrue(prompt.contains("Favorito: Kayak"));
            assertFalse(prompt.contains("ID 1 |"), "el favorito no se vuelve a recomendar");
        }

        @Test
        @DisplayName("las reseñas del usuario cuentan como gustos, incluida la nota")
        void reviewsAreProfile() {
            var trek = publication(1, "Trekking", "Montaña", 70);
            review(trek, "Muy cansado", 2, USER_ID);
            var surf = publication(2, "Surf", "Olas", 90);
            catalog(trek, surf);
            geminiJson("{\"items\":[{\"id\":2,\"reason\":\"Algo distinto a la montaña\"}]}");

            var result = service.recommend(USER_ID);

            assertTrue(result.aiGenerated());
            assertTrue(capturedUserPrompt().contains("Reseñó con 2/5: Trekking"));
        }

        @Test
        @DisplayName("si la IA no devuelve nada útil, cae a las mejor valoradas")
        void fallbackWhenAiEmpty() {
            var kayak = publication(1, "Kayak", "Lago", 80);
            var surf = publication(2, "Surf", "Olas", 90);
            catalog(kayak, surf);
            when(favoriteQueryService.handle(any(GetFavoritePublicationByProfileIdQuery.class)))
                    .thenReturn(List.of(new Favorite(new ProfileId(USER_ID), kayak)));
            geminiJson("{\"items\":[]}");

            var result = service.recommend(USER_ID);

            assertFalse(result.aiGenerated());
            assertEquals(List.of(2L), result.items().stream().map(AiFeaturesService.Suggestion::publicationId).toList());
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Búsqueda en lenguaje natural")
    class Search {

        @Test
        @DisplayName("con Gemini devuelve solo actividades reales del catálogo y lo que entendió")
        void aiSearch() {
            catalog(publication(1, "Kayak en Paracas", "Remo en el mar", 80),
                    publication(2, "Parapente", "Vuelo sobre Miraflores", 250));
            geminiJson("""
                    {"interpretation":"Buscas algo acuático por menos de S/ 100",
                     "items":[{"id":1,"reason":"Es acuática y cuesta S/ 80"},{"id":42,"reason":"no existe"}]}""");

            var result = service.search(USER_ID, "algo en el agua por menos de 100 soles");

            assertTrue(result.aiGenerated());
            assertEquals("Buscas algo acuático por menos de S/ 100", result.message());
            assertEquals(1, result.items().size());
            assertEquals("Kayak en Paracas", result.items().get(0).name());
            assertTrue(capturedUserPrompt().contains("algo en el agua por menos de 100 soles"));
        }

        @Test
        @DisplayName("si la IA no encuentra coincidencias lo explica")
        void aiNoMatches() {
            catalog(publication(1, "Kayak", "Lago", 80));
            geminiJson("{\"interpretation\":\"Buscas esquí\",\"items\":[]}");

            var result = service.search(USER_ID, "esquí en la nieve");

            assertTrue(result.items().isEmpty());
            assertTrue(result.message().startsWith("Buscas esquí. No encontré"));
        }

        @Test
        @DisplayName("sin Gemini busca por palabras clave ignorando tildes y plurales")
        void keywordFallback() {
            catalog(publication(1, "Kayak acuático", "Remo", 80),
                    publication(2, "Caminata al nevado", "Trekking de altura", 60),
                    publication(3, "Parapente", "Vuelo", 250));

            var result = service.search(USER_ID, "actividades acuaticas o caminatas");

            assertFalse(result.aiGenerated());
            assertEquals(List.of(1L, 2L), result.items().stream().map(AiFeaturesService.Suggestion::publicationId).toList());
        }

        @Test
        @DisplayName("si Gemini falla también usa palabras clave")
        void keywordFallbackOnFailure() {
            catalog(publication(1, "Rafting en el Urubamba", "Río", 120));
            when(geminiClient.isConfigured()).thenReturn(true);
            when(geminiClient.generateJson(anyString(), anyString()))
                    .thenThrow(new GeminiClient.GeminiUnavailableException("caído", null));

            var result = service.search(USER_ID, "rafting");

            assertFalse(result.aiGenerated());
            assertEquals(1, result.items().size());
        }

        @Test
        @DisplayName("limita a " + AiFeaturesService.MAX_REQUESTS_PER_MINUTE + " consultas por minuto por usuario")
        void rateLimit() {
            catalog(publication(1, "Kayak", "Lago", 80));
            for (int i = 0; i < AiFeaturesService.MAX_REQUESTS_PER_MINUTE; i++) {
                service.search(USER_ID, "kayak");
            }
            assertThrows(AiFeaturesService.RateLimitExceededException.class, () -> service.search(USER_ID, "kayak"));
            assertDoesNotThrow(() -> service.search(8L, "kayak"), "el límite es por usuario");
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Redactor de descripciones")
    class DescriptionDraft {

        private final AiFeaturesService.DescriptionRequest request = new AiFeaturesService.DescriptionRequest(
                "Kayak en Paracas", "incluye chaleco y guía, salida 8am", 120, 6, 80);

        @Test
        @DisplayName("sin Gemini configurado lanza AiNotConfiguredException")
        void notConfigured() {
            assertThrows(AiFeaturesService.AiNotConfiguredException.class,
                    () -> service.draftDescription(USER_ID, request));
        }

        @Test
        @DisplayName("envía título, duración, cupos y notas, y limpia el texto devuelto")
        void draft() {
            when(geminiClient.isConfigured()).thenReturn(true);
            when(geminiClient.generate(anyString(), anyList()))
                    .thenReturn(Optional.of("\"Rema por la **bahía** de Paracas   con chaleco y guía.\""));

            String text = service.draftDescription(USER_ID, request);

            assertEquals("Rema por la bahía de Paracas con chaleco y guía.", text);
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<GeminiClient.Turn>> turns = ArgumentCaptor.forClass(List.class);
            verify(geminiClient).generate(anyString(), turns.capture());
            String prompt = turns.getValue().get(0).text();
            assertTrue(prompt.contains("Kayak en Paracas"));
            assertTrue(prompt.contains("120 minutos"));
            assertTrue(prompt.contains("hasta 6 personas"));
            assertTrue(prompt.contains("incluye chaleco y guía"));
        }

        @Test
        @DisplayName("si Gemini no devuelve texto propaga GeminiUnavailableException")
        void emptyResponse() {
            when(geminiClient.isConfigured()).thenReturn(true);
            when(geminiClient.generate(anyString(), anyList())).thenReturn(Optional.empty());

            assertThrows(GeminiClient.GeminiUnavailableException.class,
                    () -> service.draftDescription(USER_ID, request));
        }

        @Test
        @DisplayName("nunca supera los 600 caracteres de la columna description y corta en una frase")
        void fitsColumn() {
            String sentence = "Vivirás una aventura inolvidable frente al mar de Paracas. ";
            String fitted = AiFeaturesService.fitDescription(sentence.repeat(20));

            assertTrue(fitted.length() <= AiFeaturesService.MAX_DESCRIPTION_CHARS);
            assertTrue(fitted.endsWith("."));
        }
    }
}
