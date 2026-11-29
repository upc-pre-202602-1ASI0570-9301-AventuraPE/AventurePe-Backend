package com.upc.aventurape.platform.profiles.application.internal.queryservices;

import com.upc.aventurape.platform.profiles.domain.model.aggregates.ProfileAdventurer;
import com.upc.aventurape.platform.profiles.domain.model.aggregates.ProfileEntrepreneur;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetAllProfilesAdventurerQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetAllProfilesEntrepreneurQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileAByUserIdQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileAdventurerByEmailQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileAdventurerByIdQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileEByUserIdQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileEntrepreneurByEmailQuery;
import com.upc.aventurape.platform.profiles.domain.model.queries.GetProfileEntrepreneurByIdQuery;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.UserId;
import com.upc.aventurape.platform.profiles.infrastructure.persistence.jpa.repositories.ProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Profile query services - US09, US10, US24")
class ProfileQueryServicesTest {

    @Mock
    private ProfileRepository profileRepository;

    private ProfileAdventurer adventurer() {
        return new ProfileAdventurer(new UserId(7L), "Lucía", "Vargas", "lucia@mail.com",
                "Av. Arequipa", "1520", "Lima", "15046", "Perú", "FEMALE");
    }

    private ProfileEntrepreneur entrepreneur() {
        return new ProfileEntrepreneur(new UserId(2L), "contacto@andestrek.pe", "Av. El Sol", "415",
                "Cusco", "08002", "Perú", "Andes Trek Perú");
    }

    @Test
    @DisplayName("US10 E1: lista todos los aventureros")
    void getAllAdventurers() {
        when(profileRepository.findAllAdventurers()).thenReturn(List.of(adventurer()));

        var result = new ProfileAdventureQueryServiceImpl(profileRepository).handle(new GetAllProfilesAdventurerQuery());

        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("US10 E1: lista todos los emprendedores")
    void getAllEntrepreneurs() {
        when(profileRepository.findAllEntrepreneurs()).thenReturn(List.of(entrepreneur()));

        var result = new ProfileEntrepreneurQueryServiceImpl(profileRepository).handle(new GetAllProfilesEntrepreneurQuery());

        assertEquals("Andes Trek Perú", result.get(0).getName());
    }

    @Test
    @DisplayName("US09 E1: muestra el perfil del aventurero por id")
    void getAdventurerById() {
        var profile = adventurer();
        when(profileRepository.findAdventurerById(3L)).thenReturn(Optional.of(profile));

        var result = new ProfileAdventureQueryServiceImpl(profileRepository).handle(new GetProfileAdventurerByIdQuery(3L));

        assertSame(profile, result.orElseThrow());
    }

    @Test
    @DisplayName("US09: devuelve vacío cuando el aventurero no tiene perfil")
    void getAdventurerByIdNotFound() {
        when(profileRepository.findAdventurerById(99L)).thenReturn(Optional.empty());

        assertTrue(new ProfileAdventureQueryServiceImpl(profileRepository)
                .handle(new GetProfileAdventurerByIdQuery(99L)).isEmpty());
    }

    @Test
    @DisplayName("US09: busca el perfil del aventurero por correo")
    void getAdventurerByEmail() {
        when(profileRepository.findAdventurerByEmail("lucia@mail.com")).thenReturn(Optional.of(adventurer()));

        var result = new ProfileAdventureQueryServiceImpl(profileRepository)
                .handle(new GetProfileAdventurerByEmailQuery("lucia@mail.com"));

        assertEquals("Lucía", result.orElseThrow().getFirstName());
    }

    @Test
    @DisplayName("US09: busca el perfil del aventurero por el id de su usuario")
    void getAdventurerByUserId() {
        when(profileRepository.findAdventurerByUserId(new UserId(7L))).thenReturn(Optional.of(adventurer()));

        var result = new ProfileAdventureQueryServiceImpl(profileRepository).handle(new GetProfileAByUserIdQuery(7L));

        assertEquals(7L, result.orElseThrow().getUserId().userId());
    }

    @Test
    @DisplayName("US24 E1: muestra el perfil del negocio por id")
    void getEntrepreneurById() {
        var profile = entrepreneur();
        when(profileRepository.findEntrepreneurById(4L)).thenReturn(Optional.of(profile));

        var result = new ProfileEntrepreneurQueryServiceImpl(profileRepository)
                .handle(new GetProfileEntrepreneurByIdQuery(4L));

        assertSame(profile, result.orElseThrow());
    }

    @Test
    @DisplayName("US24: busca el perfil del negocio por correo")
    void getEntrepreneurByEmail() {
        when(profileRepository.findEntrepreneurByEmail("contacto@andestrek.pe")).thenReturn(Optional.of(entrepreneur()));

        var result = new ProfileEntrepreneurQueryServiceImpl(profileRepository)
                .handle(new GetProfileEntrepreneurByEmailQuery("contacto@andestrek.pe"));

        assertTrue(result.isPresent());
    }

    @Test
    @DisplayName("US24: busca el perfil del negocio por el id de su usuario")
    void getEntrepreneurByUserId() {
        when(profileRepository.findEntrepreneurByUserId(new UserId(2L))).thenReturn(Optional.of(entrepreneur()));

        var result = new ProfileEntrepreneurQueryServiceImpl(profileRepository).handle(new GetProfileEByUserIdQuery(2L));

        assertEquals(2L, result.orElseThrow().getUserId().userId());
    }

    @Test
    @DisplayName("US24: devuelve vacío cuando el emprendedor aún no completó su perfil")
    void getEntrepreneurByUserIdNotFound() {
        when(profileRepository.findEntrepreneurByUserId(new UserId(55L))).thenReturn(Optional.empty());

        assertTrue(new ProfileEntrepreneurQueryServiceImpl(profileRepository)
                .handle(new GetProfileEByUserIdQuery(55L)).isEmpty());
    }
}
