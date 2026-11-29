package com.upc.aventurape.platform.profiles.domain.model;

import com.upc.aventurape.platform.profiles.domain.model.commands.CreateProfileAdventurerCommand;
import com.upc.aventurape.platform.profiles.domain.model.commands.CreateProfileEntrepreneurCommand;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.Gender;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.Genders;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.NameEntrepreneurship;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.PersonName;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.StreetAddress;
import com.upc.aventurape.platform.profiles.domain.model.valueobjects.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Validaciones de perfiles - US09 E2, US24 E2")
class ProfileValidationTest {

    // ---------------------------------------------------------------- comando del aventurero (US09 E2)

    @ParameterizedTest(name = "nombre = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("US09 E2: el nombre es obligatorio")
    void adventurerFirstNameRequired(String firstName) {
        var ex = assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, firstName, "Vargas", "a@mail.com", "Calle", "1", "Lima", "15046", "Perú", "FEMALE"));
        assertEquals("FirstName must not be null or blank", ex.getMessage());
    }

    @ParameterizedTest(name = "apellido = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US09 E2: el apellido es obligatorio")
    void adventurerLastNameRequired(String lastName) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, "Lucía", lastName, "a@mail.com", "Calle", "1", "Lima", "15046", "Perú", "FEMALE"));
    }

    @ParameterizedTest(name = "correo = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US09 E2: el correo es obligatorio")
    void adventurerEmailRequired(String email) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, "Lucía", "Vargas", email, "Calle", "1", "Lima", "15046", "Perú", "FEMALE"));
    }

    @ParameterizedTest(name = "ciudad = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US09 E2: la ciudad es obligatoria")
    void adventurerCityRequired(String city) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, "Lucía", "Vargas", "a@mail.com", "Calle", "1", city, "15046", "Perú", "FEMALE"));
    }

    @ParameterizedTest(name = "código postal = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US09 E2: el código postal es obligatorio")
    void adventurerPostalCodeRequired(String postalCode) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, "Lucía", "Vargas", "a@mail.com", "Calle", "1", "Lima", postalCode, "Perú", "FEMALE"));
    }

    @ParameterizedTest(name = "género = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US09 E2: el género es obligatorio")
    void adventurerGenderRequired(String gender) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileAdventurerCommand(
                1L, "Lucía", "Vargas", "a@mail.com", "Calle", "1", "Lima", "15046", "Perú", gender));
    }

    // ---------------------------------------------------------------- comando del emprendedor (US24 E2)

    @ParameterizedTest(name = "nombre de la empresa = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US24 E2: el nombre de la empresa es obligatorio")
    void entrepreneurNameRequired(String name) {
        var ex = assertThrows(IllegalArgumentException.class, () -> new CreateProfileEntrepreneurCommand(
                1L, "a@mail.com", "Calle", "1", "Cusco", "08002", "Perú", name));
        assertEquals("Name must not be null or blank", ex.getMessage());
    }

    @ParameterizedTest(name = "calle = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US24 E2: la dirección (calle) es obligatoria")
    void entrepreneurStreetRequired(String street) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileEntrepreneurCommand(
                1L, "a@mail.com", street, "1", "Cusco", "08002", "Perú", "Andes Trek"));
    }

    @ParameterizedTest(name = "número de contacto = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US24 E2: el número es obligatorio")
    void entrepreneurNumberRequired(String number) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileEntrepreneurCommand(
                1L, "a@mail.com", "Calle", number, "Cusco", "08002", "Perú", "Andes Trek"));
    }

    @ParameterizedTest(name = "país = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("US24 E2: el país es obligatorio")
    void entrepreneurCountryRequired(String country) {
        assertThrows(IllegalArgumentException.class, () -> new CreateProfileEntrepreneurCommand(
                1L, "a@mail.com", "Calle", "1", "Cusco", "08002", country, "Andes Trek"));
    }

    @Test
    @DisplayName("US24 E1: con todos los campos el comando se crea correctamente")
    void entrepreneurCommandWithAllFieldsIsValid() {
        var command = new CreateProfileEntrepreneurCommand(
                1L, "a@mail.com", "Calle", "1", "Cusco", "08002", "Perú", "Andes Trek");

        assertEquals("Andes Trek", command.name());
    }

    // ---------------------------------------------------------------- objetos de valor

    @Test
    @DisplayName("PersonName: arma el nombre completo")
    void personNameFullName() {
        assertEquals("Lucía Vargas", new PersonName("Lucía", "Vargas").getFullName());
    }

    @Test
    @DisplayName("PersonName: rechaza nombre o apellido vacío")
    void personNameRejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> new PersonName("", "Vargas"));
        assertThrows(IllegalArgumentException.class, () -> new PersonName("Lucía", null));
    }

    @Test
    @DisplayName("StreetAddress: rechaza calle, ciudad, código postal o país vacíos")
    void streetAddressRejectsBlankParts() {
        assertThrows(IllegalArgumentException.class, () -> new StreetAddress("", "1", "Lima", "15046", "Perú"));
        assertThrows(IllegalArgumentException.class, () -> new StreetAddress("Calle", "1", " ", "15046", "Perú"));
        assertThrows(IllegalArgumentException.class, () -> new StreetAddress("Calle", "1", "Lima", null, "Perú"));
        assertThrows(IllegalArgumentException.class, () -> new StreetAddress("Calle", "1", "Lima", "15046", ""));
    }

    @Test
    @DisplayName("StreetAddress: formatea la dirección completa")
    void streetAddressFormatsFullAddress() {
        var address = new StreetAddress("Av. Arequipa", "1520", "Lima", "15046", "Perú");

        assertEquals("Av. Arequipa 1520, Lima, 15046, Perú", address.getAddress());
    }

    @Test
    @DisplayName("NameEntrepreneurship: no acepta nombre nulo ni vacío")
    void nameEntrepreneurshipRejectsEmpty() {
        assertThrows(IllegalArgumentException.class, () -> new NameEntrepreneurship(null));
        assertThrows(IllegalArgumentException.class, () -> new NameEntrepreneurship(""));
        assertEquals("Andes Trek", new NameEntrepreneurship("Andes Trek").nameEntrepreneurship());
    }

    @Test
    @DisplayName("Gender: acepta MALE, FEMALE y NONBINARY y los convierte a enum")
    void genderAcceptsKnownValues() {
        assertEquals(Genders.MALE, new Gender("MALE").convertToEnum());
        assertEquals(Genders.FEMALE, new Gender("FEMALE").convertToEnum());
        assertEquals(Genders.NONBINARY, new Gender("NONBINARY").convertToEnum());
    }

    @Test
    @DisplayName("Gender: rechaza valores vacíos o desconocidos")
    void genderRejectsUnknownValues() {
        assertThrows(IllegalArgumentException.class, () -> new Gender(null));
        assertThrows(IllegalArgumentException.class, () -> new Gender(""));
        assertThrows(IllegalArgumentException.class, () -> new Gender("male"));
    }

    @Test
    @DisplayName("UserId: no permite ids negativos")
    void userIdCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new UserId(-1L));
        assertEquals(0L, new UserId(0L).userId());
    }
}
