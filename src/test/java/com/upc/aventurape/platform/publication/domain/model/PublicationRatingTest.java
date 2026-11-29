package com.upc.aventurape.platform.publication.domain.model;

import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.entities.Adventure;
import com.upc.aventurape.platform.publication.domain.model.entities.Comment;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.AdventureId;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.CommentManager;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.EntrepreneurId;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.ProfileId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Calificaciones y reglas de dominio de publicaciones - US16, US17, US26")
class PublicationRatingTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Publication newPublication() {
        return new Publication(new EntrepreneurId(2L), new Adventure("Surf", "Clases de surf", 8, 120), 90, "img");
    }

    private Comment comment(Publication publication, int stars) {
        return new Comment(publication, "reseña de " + stars + " estrellas", (short) stars);
    }

    @Test
    @DisplayName("US26 E3: el promedio de la actividad es la media de las estrellas recibidas")
    void averageRatingIsMeanOfStars() {
        var publication = newPublication();
        publication.addComment(comment(publication, 5));
        publication.addComment(comment(publication, 4));
        publication.addComment(comment(publication, 3));

        assertEquals(4.0, publication.getAverageRating());
    }

    @Test
    @DisplayName("US26 E4: sin reseñas el promedio es 0")
    void averageRatingWithoutReviewsIsZero() {
        assertEquals(0.0, newPublication().getAverageRating());
    }

    @Test
    @DisplayName("US17 E1: al agregar una reseña queda enlazada a la actividad")
    void addCommentLinksItToPublication() {
        var publication = newPublication();
        var review = comment(publication, 5);

        publication.addComment(review);

        assertTrue(publication.getComments().contains(review));
        assertSame(publication, review.getPublication());
    }

    @Test
    @DisplayName("US33 E1: al quitar una reseña ya no cuenta para el promedio")
    void removeCommentUpdatesAverage() {
        var publication = newPublication();
        var five = comment(publication, 5);
        var one = comment(publication, 1);
        publication.addComment(five);
        publication.addComment(one);
        assertEquals(3.0, publication.getAverageRating());

        publication.removeComment(one);

        assertEquals(5.0, publication.getAverageRating());
        assertNull(one.getPublication());
    }

    @Test
    @DisplayName("US16 E1: CommentManager redondea el promedio a un decimal")
    void commentManagerRoundsToOneDecimal() {
        var publication = newPublication();
        var comments = List.of(comment(publication, 5), comment(publication, 4), comment(publication, 4)); // 4.33

        assertEquals(4.3, new CommentManager().calculateRating(comments));
    }

    @Test
    @DisplayName("CommentManager: sin comentarios el promedio es 0")
    void commentManagerWithoutComments() {
        assertEquals(0.0, new CommentManager().calculateRating(List.of()));
    }

    @Test
    @DisplayName("US22: actualizar el costo y el emprendedor modifica la publicación")
    void updateCostAndEntrepreneur() {
        var publication = newPublication();

        publication.updateCost(150);
        publication.updateEntrepreneurId(new EntrepreneurId(9L));

        assertEquals(150, publication.getCost());
        assertEquals(9L, publication.getEntrepreneurId().entrepreneurId());
    }

    @Test
    @DisplayName("US21: una publicación vacía empieza con valores por defecto seguros")
    void defaultPublicationValues() {
        var publication = new Publication();

        assertEquals(0, publication.getCost());
        assertEquals("", publication.getImage());
        assertEquals(0.0, publication.getRating());
        assertNotNull(publication.getAdventure());
    }

    @Test
    @DisplayName("Los identificadores no pueden ser negativos")
    void identifiersCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new EntrepreneurId(-1L));
        assertThrows(IllegalArgumentException.class, () -> new ProfileId(-1L));
        assertThrows(IllegalArgumentException.class, () -> new AdventureId(-1L));
        assertEquals(0L, new EntrepreneurId().entrepreneurId());
    }

    @Test
    @DisplayName("Un comentario nuevo guarda el texto y la calificación recibidos")
    void commentStoresContentAndRating() {
        var publication = newPublication();

        var review = new Comment(publication, "Excelente", (short) 5);

        assertEquals("Excelente", review.getContent());
        assertEquals(Short.valueOf((short) 5), review.getRating());
    }
}
