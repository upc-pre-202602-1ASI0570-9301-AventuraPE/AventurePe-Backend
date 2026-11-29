package com.upc.aventurape.platform.iam.infrastructure.hashing.bcrypt.services;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HashingServiceImpl - contraseñas seguras (US07, US08, US19, US20)")
class HashingServiceImplTest {

    private final HashingServiceImpl hashingService = new HashingServiceImpl();

    @Test
    @DisplayName("La contraseña cifrada es distinta del texto plano")
    void encodedPasswordIsNotPlainText() {
        String encoded = hashingService.encode("Aventura123!");

        assertNotEquals("Aventura123!", encoded);
        assertTrue(encoded.startsWith("$2"), "debe ser un hash BCrypt");
    }

    @Test
    @DisplayName("La contraseña correcta coincide con su hash")
    void correctPasswordMatches() {
        String encoded = hashingService.encode("Aventura123!");

        assertTrue(hashingService.matches("Aventura123!", encoded));
    }

    @Test
    @DisplayName("Una contraseña incorrecta no coincide con el hash")
    void wrongPasswordDoesNotMatch() {
        String encoded = hashingService.encode("Aventura123!");

        assertFalse(hashingService.matches("otra-clave", encoded));
    }

    @Test
    @DisplayName("Dos cifrados de la misma contraseña producen hashes distintos (salt aleatoria)")
    void sameRawPasswordGivesDifferentHashes() {
        assertNotEquals(hashingService.encode("Aventura123!"), hashingService.encode("Aventura123!"));
    }
}
