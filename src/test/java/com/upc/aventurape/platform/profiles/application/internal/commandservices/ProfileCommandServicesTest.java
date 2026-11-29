package com.upc.aventurape.platform.profiles.application.internal.commandservices;

import com.upc.aventurape.platform.profiles.domain.model.aggregates.Profile;
import com.upc.aventurape.platform.profiles.domain.model.aggregates.ProfileAdventurer;
import com.upc.aventurape.platform.profiles.domain.model.aggregates.ProfileEntrepreneur;
import com.upc.aventurape.platform.profiles.domain.model.commands.CreateProfileAdventurerCommand;
import com.upc.aventurape.platform.profiles.domain.model.commands.CreateProfileEntrepreneurCommand;
import com.upc.aventurape.platform.profiles.infrastructure.persistence.jpa.repositories.ProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("Profile command services - US09, US24")
class ProfileCommandServicesTest {

    @Mock
    private ProfileRepository profileRepository;

    private CreateProfileAdventurerCommand adventurerCommand() {
        return new CreateProfileAdventurerCommand(7L, "Lucía", "Vargas", "lucia@mail.com",
                "Av. Arequipa", "1520", "Lima", "15046", "Perú", "FEMALE");
    }

    private CreateProfileEntrepreneurCommand entrepreneurCommand() {
        return new CreateProfileEntrepreneurCommand(2L, "contacto@andestrek.pe", "Av. El Sol", "415",
                "Cusco", "08002", "Perú", "Andes Trek Perú");
    }

    // ---------------------------------------------------------------- US09: perfil de aventurero

    @Test
    @DisplayName("US09 E1: guarda el perfil del aventurero con todos sus datos")
    void createAdventurerProfileSavesData() {
        // Arrange
        var service = new ProfileAdventurerCommandServiceImpl(profileRepository);

        // Act
        ProfileAdventurer result = service.handle(adventurerCommand());

        // Assert
        var captor = ArgumentCaptor.forClass(Profile.class);
        verify(profileRepository).save(captor.capture());
        assertSame(result, captor.getValue());
        assertEquals("Lucía", result.getFirstName());
        assertEquals("Vargas", result.getLastName());
        assertEquals("lucia@mail.com", result.getEmailAddress());
        assertEquals("Av. Arequipa", result.getStreetAddress());
        assertEquals("FEMALE", result.getGender());
        assertEquals(7L, result.getUserId().userId());
    }

    @Test
    @DisplayName("US09 E2: no se guarda el perfil si hay un campo obligatorio vacío")
    void createAdventurerProfileWithBlankFieldIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                7L, "", "Vargas", "lucia@mail.com", "Av. Arequipa", "1520", "Lima", "15046", "Perú", "FEMALE"));

        verify(profileRepository, never()).save(any());
    }

    @Test
    @DisplayName("US09: rechaza un género que no sea MALE, FEMALE o NONBINARY")
    void createAdventurerProfileWithInvalidGenderFails() {
        var command = new CreateProfileAdventurerCommand(7L, "Lucía", "Vargas", "lucia@mail.com",
                "Av. Arequipa", "1520", "Lima", "15046", "Perú", "OTRO");
        var service = new ProfileAdventurerCommandServiceImpl(profileRepository);

        var ex = assertThrows(IllegalArgumentException.class, () -> service.handle(command));

        assertEquals("Gender is not valid", ex.getMessage());
        verify(profileRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- US24: perfil del negocio

    @Test
    @DisplayName("US24 E1: guarda la información del negocio del emprendedor")
    void createEntrepreneurProfileSavesData() {
        // Arrange
        var service = new ProfileEntrepreneurCommandServiceImpl(profileRepository);

        // Act
        var result = service.handle(entrepreneurCommand());

        // Assert
        assertTrue(result.isPresent());
        ProfileEntrepreneur profile = result.get();
        verify(profileRepository).save(profile);
        assertEquals("Andes Trek Perú", profile.getName());
        assertEquals("contacto@andestrek.pe", profile.getEmail());
        assertEquals("Av. El Sol", profile.getStreet());
        assertEquals("415", profile.getNumber());
        assertEquals("Cusco", profile.getCity());
        assertEquals("08002", profile.getPostalCode());
        assertEquals("Perú", profile.getCountry());
        assertEquals(2L, profile.getUserId().userId());
    }

    @Test
    @DisplayName("US24 E2: no se guarda el negocio si falta el nombre de la empresa")
    void createEntrepreneurProfileWithoutNameIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileEntrepreneurCommand(
                2L, "contacto@andestrek.pe", "Av. El Sol", "415", "Cusco", "08002", "Perú", " "));

        verify(profileRepository, never()).save(any());
    }
}
