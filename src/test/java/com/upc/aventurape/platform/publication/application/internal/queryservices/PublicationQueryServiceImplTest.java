package com.upc.aventurape.platform.publication.application.internal.queryservices;

import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.entities.Adventure;
import com.upc.aventurape.platform.publication.domain.model.entities.Comment;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAdventureByPublicationIdQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAllCommentsQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAllPublicationsQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetCommentsByPublicationIdQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetFavoritePublicationsByProfileIdOrderedByRatingQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetPublicationByEntrepeneurIdQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetPublicationByIdQuery;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.EntrepreneurId;
import com.upc.aventurape.platform.publication.infrastructure.persistence.jpa.repositories.PublicationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PublicationQueryServiceImpl - US10, US15, US26, US28, US29")
class PublicationQueryServiceImplTest {

    @Mock
    private PublicationRepository publicationRepository;

    private PublicationQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PublicationQueryServiceImpl(publicationRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Publication publication(Long id, long entrepreneurId, String name, short... ratings) {
        var adventure = new Adventure(name, "Descripción de " + name, 10, 120);
        var publication = new Publication(new EntrepreneurId(entrepreneurId), adventure, 100, "img");
        publication.setId(id);
        for (short rating : ratings) {
            publication.addComment(new Comment(publication, "comentario", rating));
        }
        return publication;
    }

    // ---------------------------------------------------------------- US28 / US10: listar actividades

    @Test
    @DisplayName("US28 E1 / US10 E1: devuelve todas las actividades con sus datos")
    void getAllPublicationsReturnsEverything() {
        when(publicationRepository.findAll()).thenReturn(List.of(
                publication(1L, 2L, "Trekking"), publication(2L, 3L, "Surf")));

        var result = service.handle(new GetAllPublicationsQuery());

        assertEquals(2, result.size());
        assertEquals("Trekking", result.get(0).getAdventure().getNameActivity());
        assertEquals(10, result.get(0).getAdventure().getCantPeople());
        assertEquals(100, result.get(0).getCost());
        assertEquals("img", result.get(0).getImage());
        assertNotNull(result.get(0).getAdventure().getDescription());
    }

    @Test
    @DisplayName("US28 E2: sin actividades registradas devuelve una lista vacía")
    void getAllPublicationsWhenNoneExist() {
        when(publicationRepository.findAll()).thenReturn(List.of());

        assertTrue(service.handle(new GetAllPublicationsQuery()).isEmpty());
    }

    // ---------------------------------------------------------------- US15 / US29: detalle

    @Test
    @DisplayName("US15 E1 / US29 E1: devuelve el detalle de la actividad por id")
    void getPublicationById() {
        var publication = publication(5L, 2L, "Rafting");
        when(publicationRepository.findById(5L)).thenReturn(Optional.of(publication));

        var result = service.handle(new GetPublicationByIdQuery(5L));

        assertSame(publication, result.orElseThrow());
    }

    @Test
    @DisplayName("US15: devuelve vacío cuando la actividad no existe")
    void getPublicationByIdNotFound() {
        when(publicationRepository.findById(404L)).thenReturn(Optional.empty());

        assertTrue(service.handle(new GetPublicationByIdQuery(404L)).isEmpty());
    }

    @Test
    @DisplayName("US15: devuelve la aventura (nombre, descripción, duración) de una actividad")
    void getAdventureByPublicationId() {
        when(publicationRepository.findById(5L)).thenReturn(Optional.of(publication(5L, 2L, "Rafting")));

        var result = service.handle(new GetAdventureByPublicationIdQuery(5L));

        assertEquals("Rafting", result.orElseThrow().getNameActivity());
        assertEquals(120, result.orElseThrow().getTimeDuration());
    }

    @Test
    @DisplayName("US29 E1: devuelve los comentarios de la actividad")
    void getCommentsByPublicationId() {
        when(publicationRepository.findById(5L)).thenReturn(
                Optional.of(publication(5L, 2L, "Rafting", (short) 5, (short) 3)));

        var result = service.handle(new GetCommentsByPublicationIdQuery(5L));

        assertEquals(2, result.orElseThrow().size());
    }

    @Test
    @DisplayName("US29 E2: una actividad sin comentarios devuelve lista vacía")
    void getCommentsOfPublicationWithoutComments() {
        when(publicationRepository.findById(5L)).thenReturn(Optional.of(publication(5L, 2L, "Rafting")));

        var result = service.handle(new GetCommentsByPublicationIdQuery(5L));

        assertTrue(result.orElseThrow().isEmpty());
    }

    @Test
    @DisplayName("US29: comentarios de una actividad inexistente devuelven vacío")
    void getCommentsOfMissingPublication() {
        when(publicationRepository.findById(404L)).thenReturn(Optional.empty());

        assertTrue(service.handle(new GetCommentsByPublicationIdQuery(404L)).isEmpty());
    }

    @Test
    @DisplayName("US29: reúne los comentarios de todas las actividades")
    void getAllComments() {
        when(publicationRepository.findAll()).thenReturn(List.of(
                publication(1L, 2L, "Trekking", (short) 5),
                publication(2L, 3L, "Surf", (short) 4, (short) 3)));

        var result = service.handle(new GetAllCommentsQuery());

        assertEquals(3, result.size());
    }

    @Test
    @DisplayName("US29 / US26: cuenta los comentarios de una actividad")
    void commentsCount() {
        when(publicationRepository.findById(5L)).thenReturn(
                Optional.of(publication(5L, 2L, "Rafting", (short) 5, (short) 4, (short) 3)));

        assertEquals(3L, service.getCommentsCountByPublicationId(5L));
    }

    @Test
    @DisplayName("US26: el conteo de comentarios de una actividad inexistente es 0")
    void commentsCountOfMissingPublication() {
        when(publicationRepository.findById(404L)).thenReturn(Optional.empty());

        assertEquals(0L, service.getCommentsCountByPublicationId(404L));
    }

    // ---------------------------------------------------------------- US26: estadísticas del emprendedor

    @Test
    @DisplayName("US26 E1: lista las actividades publicadas por el emprendedor")
    void getPublicationsByEntrepreneur() {
        when(publicationRepository.findByEntrepreneurId(new EntrepreneurId(2L))).thenReturn(List.of(
                publication(1L, 2L, "Trekking"), publication(2L, 2L, "Camping")));

        var result = service.handle(new GetPublicationByEntrepeneurIdQuery(2L));

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("US26 E3: ordena las actividades de mayor a menor calificación promedio")
    void publicationsOrderedByRatingDescending() {
        // Arrange
        var low = publication(1L, 2L, "Camping", (short) 2, (short) 3);        // 2.5
        var high = publication(2L, 2L, "Trekking", (short) 5, (short) 5);      // 5.0
        var mid = publication(3L, 2L, "Surf", (short) 4, (short) 3, (short) 5); // 4.0
        when(publicationRepository.findByEntrepreneurId(new EntrepreneurId(2L))).thenReturn(List.of(low, high, mid));

        // Act
        var result = service.handle(new GetFavoritePublicationsByProfileIdOrderedByRatingQuery(2L));

        // Assert
        assertEquals(List.of("Trekking", "Surf", "Camping"),
                result.stream().map(p -> p.getAdventure().getNameActivity()).toList());
    }

    @Test
    @DisplayName("US26 E3: las actividades sin reseñas quedan al final del orden por calificación")
    void unratedPublicationsComeLast() {
        var unrated = publication(1L, 2L, "Nueva");
        var rated = publication(2L, 2L, "Trekking", (short) 4);
        when(publicationRepository.findByEntrepreneurId(new EntrepreneurId(2L))).thenReturn(List.of(unrated, rated));

        var result = service.handle(new GetFavoritePublicationsByProfileIdOrderedByRatingQuery(2L));

        assertEquals("Trekking", result.get(0).getAdventure().getNameActivity());
        assertEquals("Nueva", result.get(1).getAdventure().getNameActivity());
    }

    @Test
    @DisplayName("US26 E4: un emprendedor sin actividades obtiene una lista vacía")
    void entrepreneurWithoutPublications() {
        when(publicationRepository.findByEntrepreneurId(new EntrepreneurId(9L))).thenReturn(List.of());

        assertTrue(service.handle(new GetPublicationByEntrepeneurIdQuery(9L)).isEmpty());
        assertTrue(service.handle(new GetFavoritePublicationsByProfileIdOrderedByRatingQuery(9L)).isEmpty());
    }
}
