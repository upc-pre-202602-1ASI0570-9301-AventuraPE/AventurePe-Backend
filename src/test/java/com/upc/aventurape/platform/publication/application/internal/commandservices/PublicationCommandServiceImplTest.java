package com.upc.aventurape.platform.publication.application.internal.commandservices;

import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.commands.AddCommentToPublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.AssignEntrepreneurToPublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.CreatePublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.DeleteCommentCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.DeletePublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.UpdatePublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.entities.Adventure;
import com.upc.aventurape.platform.publication.domain.model.entities.Comment;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.EntrepreneurId;
import com.upc.aventurape.platform.publication.infrastructure.persistence.jpa.repositories.FavoritePublicationRepository;
import com.upc.aventurape.platform.publication.infrastructure.persistence.jpa.repositories.PublicationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PublicationCommandServiceImpl - US16, US17, US21, US22, US23, US32, US33")
class PublicationCommandServiceImplTest {

    @Mock
    private PublicationRepository publicationRepository;
    @Mock
    private FavoritePublicationRepository favoritePublicationRepository;

    private PublicationCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PublicationCommandServiceImpl(publicationRepository, favoritePublicationRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Publication existingPublication(Long id) {
        var adventure = new Adventure("Rafting en el río Cañete", "Descenso en balsa", 12, 240);
        var publication = new Publication(new EntrepreneurId(4L), adventure, 130, "https://img/rafting.jpg");
        publication.setId(id);
        return publication;
    }

    // ---------------------------------------------------------------- US21: publicar actividad

    @Test
    @DisplayName("US21 E1: guarda la nueva actividad con todos sus datos y el emprendedor dueño")
    void createPublicationSavesActivity() {
        // Arrange
        var command = new CreatePublicationCommand(2L, "Trekking al Valle Sagrado", "Caminata de día completo",
                480, "https://img/trekking.jpg", 12, 180);

        // Act
        Publication result = service.handle(command);

        // Assert
        var captor = ArgumentCaptor.forClass(Publication.class);
        verify(publicationRepository).save(captor.capture());
        assertSame(result, captor.getValue());
        assertEquals(2L, result.getEntrepreneurId().entrepreneurId());
        assertEquals("Trekking al Valle Sagrado", result.getAdventure().getNameActivity());
        assertEquals("Caminata de día completo", result.getAdventure().getDescription());
        assertEquals(480, result.getAdventure().getTimeDuration());
        assertEquals(12, result.getAdventure().getCantPeople());
        assertEquals(180, result.getCost());
        assertEquals("https://img/trekking.jpg", result.getImage());
        assertSame(result, result.getAdventure().getPublication(), "la aventura debe quedar enlazada a su publicación");
    }

    @Test
    @DisplayName("US21 E1: una actividad nueva empieza sin calificación ni comentarios")
    void createPublicationStartsWithoutRatingNorComments() {
        var result = service.handle(new CreatePublicationCommand(2L, "Surf", "Clases", 120, "img", 8, 90));

        assertEquals(0.0, result.getRating());
        assertTrue(result.getComments().isEmpty());
    }

    @Test
    @DisplayName("US21 E2: no registra la publicación si el emprendedor no es válido")
    void createPublicationWithInvalidEntrepreneurIsRejected() {
        var command = new CreatePublicationCommand(-1L, "Surf", "Clases", 120, "img", 8, 90);

        assertThrows(IllegalArgumentException.class, () -> service.handle(command));

        verify(publicationRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- US22: editar actividad

    @Test
    @DisplayName("US22 E1: guarda los cambios de la actividad editada")
    void updatePublicationAppliesChanges() {
        // Arrange
        var publication = existingPublication(10L);
        when(publicationRepository.existsById(10L)).thenReturn(true);
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));
        when(publicationRepository.save(any(Publication.class))).then(returnsFirstArg());
        var command = new UpdatePublicationCommand(10L, 4L, "Rafting extremo", "Rápidos clase IV",
                300, "https://img/nuevo.jpg", 10, 200);

        // Act
        var result = service.handle(command);

        // Assert
        assertTrue(result.isPresent());
        Publication updated = result.get();
        assertEquals("Rafting extremo", updated.getAdventure().getNameActivity());
        assertEquals("Rápidos clase IV", updated.getAdventure().getDescription());
        assertEquals(300, updated.getAdventure().getTimeDuration());
        assertEquals(10, updated.getAdventure().getCantPeople());
        assertEquals(200, updated.getCost());
        assertEquals("https://img/nuevo.jpg", updated.getImage());
        verify(publicationRepository).save(publication);
    }

    @Test
    @DisplayName("US22: si la actividad no tenía detalle de aventura, se crea uno nuevo al editar")
    void updatePublicationCreatesMissingAdventure() {
        var publication = existingPublication(10L);
        publication.setAdventure(null);
        when(publicationRepository.existsById(10L)).thenReturn(true);
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));
        when(publicationRepository.save(any(Publication.class))).then(returnsFirstArg());

        var result = service.handle(new UpdatePublicationCommand(10L, 4L, "Nuevo", "Desc", 60, "img", 5, 50));

        assertNotNull(result.orElseThrow().getAdventure());
        assertEquals("Nuevo", result.orElseThrow().getAdventure().getNameActivity());
        assertSame(publication, publication.getAdventure().getPublication());
    }

    @Test
    @DisplayName("US22 E2: no edita una actividad que no existe")
    void updateMissingPublicationFails() {
        when(publicationRepository.existsById(99L)).thenReturn(false);

        var ex = assertThrows(IllegalArgumentException.class,
                () -> service.handle(new UpdatePublicationCommand(99L, 4L, "x", "x", 1, "x", 1, 1)));

        assertEquals("Publication does not exist", ex.getMessage());
        verify(publicationRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- US23 / US32: eliminar actividad

    @Test
    @DisplayName("US23 E1 / US32 E1: elimina primero sus favoritos y luego la actividad")
    void deletePublicationRemovesFavoritesThenPublication() {
        when(publicationRepository.existsById(10L)).thenReturn(true);

        service.handle(new DeletePublicationCommand(10L));

        InOrder order = inOrder(favoritePublicationRepository, publicationRepository);
        order.verify(favoritePublicationRepository).deleteByPublicationId(10L);
        order.verify(publicationRepository).deleteById(10L);
    }

    @Test
    @DisplayName("US23 E2 / US32 E2: si la actividad no existe no se elimina nada")
    void deleteMissingPublicationDoesNothing() {
        when(publicationRepository.existsById(99L)).thenReturn(false);

        var ex = assertThrows(IllegalArgumentException.class, () -> service.handle(new DeletePublicationCommand(99L)));

        assertEquals("Publication does not exist", ex.getMessage());
        verify(favoritePublicationRepository, never()).deleteByPublicationId(any());
        verify(publicationRepository, never()).deleteById(any());
    }

    // ---------------------------------------------------------------- US16 / US17: calificar y reseñar

    @Test
    @DisplayName("US17 E1: guarda la reseña en la actividad y la deja visible en su lista de comentarios")
    void addCommentStoresReview() {
        // Arrange
        var publication = existingPublication(10L);
        when(publicationRepository.existsById(10L)).thenReturn(true);
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));

        // Act
        Comment comment = service.handle(new AddCommentToPublicationCommand(10L, "¡Excelente experiencia!", (short) 5));

        // Assert
        assertEquals("¡Excelente experiencia!", comment.getContent());
        assertEquals(Short.valueOf((short) 5), comment.getRating());
        assertSame(publication, comment.getPublication());
        assertTrue(publication.getComments().contains(comment));
        verify(publicationRepository).save(publication);
    }

    @Test
    @DisplayName("US16 E1: la calificación (1 a 5 estrellas) se refleja en el promedio de la actividad")
    void addedRatingsAffectAverage() {
        var publication = existingPublication(10L);
        when(publicationRepository.existsById(10L)).thenReturn(true);
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));

        service.handle(new AddCommentToPublicationCommand(10L, "Muy bien", (short) 5));
        service.handle(new AddCommentToPublicationCommand(10L, "Regular", (short) 3));

        assertEquals(4.0, publication.getAverageRating());
    }

    @Test
    @DisplayName("US17: no se puede reseñar una actividad que no existe")
    void addCommentToMissingPublicationFails() {
        when(publicationRepository.existsById(99L)).thenReturn(false);

        var ex = assertThrows(IllegalArgumentException.class,
                () -> service.handle(new AddCommentToPublicationCommand(99L, "hola", (short) 4)));

        assertEquals("Publication does not exist", ex.getMessage());
        verify(publicationRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- asignación de emprendedor

    @Test
    @DisplayName("Reasigna una actividad a otro emprendedor")
    void assignEntrepreneurUpdatesOwner() {
        var publication = existingPublication(10L);
        when(publicationRepository.existsById(10L)).thenReturn(true);
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));

        service.handle(new AssignEntrepreneurToPublicationCommand(10L, new EntrepreneurId(8L)));

        assertEquals(8L, publication.getEntrepreneurId().entrepreneurId());
        verify(publicationRepository).save(publication);
    }

    @Test
    @DisplayName("No reasigna una actividad que no existe")
    void assignEntrepreneurToMissingPublicationFails() {
        when(publicationRepository.existsById(99L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> service.handle(new AssignEntrepreneurToPublicationCommand(99L, new EntrepreneurId(8L))));

        verify(publicationRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- US33: eliminar comentario (admin)

    private Comment commentWithId(Publication publication, long id, String text) {
        var comment = new Comment(publication, text, (short) 4);
        ReflectionTestUtils.setField(comment, "id", id);
        publication.addComment(comment);
        return comment;
    }

    @Test
    @DisplayName("US33 E1: elimina el comentario seleccionado de la actividad")
    void deleteCommentRemovesIt() {
        // Arrange
        var publication = existingPublication(10L);
        var inappropriate = commentWithId(publication, 1L, "Comentario inapropiado");
        var kept = commentWithId(publication, 2L, "Muy buena actividad");
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));

        // Act
        service.handle(new DeleteCommentCommand(10L, 1L));

        // Assert
        assertFalse(publication.getComments().contains(inappropriate));
        assertTrue(publication.getComments().contains(kept));
        assertNull(inappropriate.getPublication(), "el comentario eliminado queda desvinculado");
        verify(publicationRepository).save(publication);
    }

    @Test
    @DisplayName("US33 E2: si el comentario no existe no se modifica la actividad")
    void deleteUnknownCommentFails() {
        var publication = existingPublication(10L);
        commentWithId(publication, 1L, "Comentario");
        when(publicationRepository.findById(10L)).thenReturn(Optional.of(publication));

        var ex = assertThrows(RuntimeException.class, () -> service.handle(new DeleteCommentCommand(10L, 77L)));

        assertEquals("Comment not found", ex.getMessage());
        assertEquals(1, publication.getComments().size());
        verify(publicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("US33: no se puede eliminar un comentario de una actividad inexistente")
    void deleteCommentOfMissingPublicationFails() {
        when(publicationRepository.findById(99L)).thenReturn(Optional.empty());

        var ex = assertThrows(RuntimeException.class, () -> service.handle(new DeleteCommentCommand(99L, 1L)));

        assertEquals("Publication not found", ex.getMessage());
    }
}
