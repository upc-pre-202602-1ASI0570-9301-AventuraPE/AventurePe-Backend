package com.upc.aventurape.platform.publication.application.internal;

import com.upc.aventurape.platform.publication.application.internal.commandservices.FavoritePublicationCommandServiceImpl;
import com.upc.aventurape.platform.publication.application.internal.queryservices.FavoritePublicationQueryServiceImpl;
import com.upc.aventurape.platform.publication.domain.model.aggregates.Publication;
import com.upc.aventurape.platform.publication.domain.model.commands.CreateFavoritePublicationCommand;
import com.upc.aventurape.platform.publication.domain.model.commands.DeleteFavoriteCommand;
import com.upc.aventurape.platform.publication.domain.model.entities.Adventure;
import com.upc.aventurape.platform.publication.domain.model.entities.Favorite;
import com.upc.aventurape.platform.publication.domain.model.queries.GetAllFavoritePublicationsQuery;
import com.upc.aventurape.platform.publication.domain.model.queries.GetFavoritePublicationByProfileIdQuery;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.EntrepreneurId;
import com.upc.aventurape.platform.publication.domain.model.valueobjects.ProfileId;
import com.upc.aventurape.platform.publication.infrastructure.persistence.jpa.repositories.FavoritePublicationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Favoritos - US18")
class FavoritePublicationServicesTest {

    @Mock
    private FavoritePublicationRepository favoriteRepository;

    private Publication publication(Long id) {
        var publication = new Publication(new EntrepreneurId(2L),
                new Adventure("Trekking", "Caminata", 12, 480), 180, "img");
        publication.setId(id);
        return publication;
    }

    // ---------------------------------------------------------------- E1: agregar a favoritos

    @Test
    @DisplayName("US18 E1: al pulsar el corazón guarda la actividad en los favoritos del aventurero")
    void addFavoriteStoresPublicationForProfile() {
        // Arrange
        when(favoriteRepository.save(any(Favorite.class))).then(returnsFirstArg());
        var service = new FavoritePublicationCommandServiceImpl(favoriteRepository);
        var publication = publication(5L);

        // Act
        Favorite result = service.handle(new CreateFavoritePublicationCommand(new ProfileId(7L), publication));

        // Assert
        var captor = ArgumentCaptor.forClass(Favorite.class);
        verify(favoriteRepository).save(captor.capture());
        assertSame(result, captor.getValue());
        assertEquals(7L, result.getProfileId().profileId());
        assertSame(publication, result.getPublication());
    }

    // ---------------------------------------------------------------- E3: eliminar de favoritos

    @Test
    @DisplayName("US18 E3: al pulsar la papelera retira la actividad de la lista de favoritos")
    void deleteFavoriteRemovesIt() {
        var service = new FavoritePublicationCommandServiceImpl(favoriteRepository);

        service.handle(new DeleteFavoriteCommand(11L));

        verify(favoriteRepository).deleteById(11L);
    }

    // ---------------------------------------------------------------- E2 / E4: ver favoritos

    @Test
    @DisplayName("US18 E2: muestra las actividades marcadas como favoritas por el aventurero")
    void getFavoritesByProfile() {
        var profileId = new ProfileId(7L);
        when(favoriteRepository.findByProfileId(profileId)).thenReturn(List.of(
                new Favorite(profileId, publication(5L)), new Favorite(profileId, publication(6L))));
        var service = new FavoritePublicationQueryServiceImpl(favoriteRepository);

        var result = service.handle(new GetFavoritePublicationByProfileIdQuery(profileId));

        assertEquals(2, result.size());
        assertEquals("Trekking", result.get(0).getPublication().getAdventure().getNameActivity());
    }

    @Test
    @DisplayName("US18 E4: sin favoritos guardados devuelve una lista vacía")
    void getFavoritesWhenNoneSaved() {
        var profileId = new ProfileId(8L);
        when(favoriteRepository.findByProfileId(profileId)).thenReturn(List.of());
        var service = new FavoritePublicationQueryServiceImpl(favoriteRepository);

        assertTrue(service.handle(new GetFavoritePublicationByProfileIdQuery(profileId)).isEmpty());
    }

    @Test
    @DisplayName("US18: lista todos los favoritos registrados")
    void getAllFavorites() {
        when(favoriteRepository.findAll()).thenReturn(List.of(new Favorite(new ProfileId(7L), publication(5L))));
        var service = new FavoritePublicationQueryServiceImpl(favoriteRepository);

        assertEquals(1, service.handle(new GetAllFavoritePublicationsQuery()).size());
    }

    @Test
    @DisplayName("US18 / US26: cuenta cuántos aventureros marcaron como favorita una actividad")
    void countFavoritesByPublication() {
        when(favoriteRepository.countByPublicationId(5L)).thenReturn(3L);
        var service = new FavoritePublicationQueryServiceImpl(favoriteRepository);

        assertEquals(3L, service.getCountByPublicationId(5L));
    }
}
