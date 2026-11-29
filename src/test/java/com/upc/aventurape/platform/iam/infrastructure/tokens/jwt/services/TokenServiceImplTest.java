package com.upc.aventurape.platform.iam.infrastructure.tokens.jwt.services;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("TokenServiceImpl - sesión con JWT (US08, US20, US34)")
class TokenServiceImplTest {

    private static final String SECRET = "WriteHereYourSecretStringForTokenSigningCredentialsWriteHere";

    private TokenServiceImpl tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new TokenServiceImpl();
        ReflectionTestUtils.setField(tokenService, "secret", SECRET);
        ReflectionTestUtils.setField(tokenService, "expirationDays", 7);
    }

    @Test
    @DisplayName("US08 E1 / US20 E1: el token generado es válido y contiene el usuario")
    void generatedTokenIsValidAndCarriesUsername() {
        String token = tokenService.generateToken("lucia_vargas");

        assertTrue(tokenService.validateToken(token));
        assertEquals("lucia_vargas", tokenService.getUsernameFromToken(token));
    }

    @Test
    @DisplayName("US34 E2: un token alterado se considera inválido")
    void tamperedTokenIsInvalid() {
        String[] parts = tokenService.generateToken("lucia_vargas").split("\\.");
        String forgedPayload = (parts[1].charAt(0) == 'A' ? "B" : "A") + parts[1].substring(1);

        assertFalse(tokenService.validateToken(parts[0] + "." + forgedPayload + "." + parts[2]));
    }

    @Test
    @DisplayName("Un texto cualquiera o vacío no es un token válido")
    void garbageTokenIsInvalid() {
        assertFalse(tokenService.validateToken("no-es-un-jwt"));
        assertFalse(tokenService.validateToken(""));
    }

    @Test
    @DisplayName("Un token firmado con otra clave es inválido")
    void tokenSignedWithAnotherSecretIsInvalid() {
        var other = new TokenServiceImpl();
        ReflectionTestUtils.setField(other, "secret", "AnotherSecretStringThatIsAlsoLongEnoughForHmacSha256Keys!!");
        ReflectionTestUtils.setField(other, "expirationDays", 7);

        assertFalse(tokenService.validateToken(other.generateToken("lucia_vargas")));
    }

    @Test
    @DisplayName("Un token vencido es inválido")
    void expiredTokenIsInvalid() {
        ReflectionTestUtils.setField(tokenService, "expirationDays", -1);

        assertFalse(tokenService.validateToken(tokenService.generateToken("lucia_vargas")));
    }

    @Test
    @DisplayName("Extrae el token del encabezado Authorization con prefijo Bearer")
    void extractsBearerTokenFromRequest() {
        HttpServletRequest request = requestWithAuthorization("Bearer abc.def.ghi");

        assertEquals("abc.def.ghi", tokenService.getBearerTokenFrom(request));
    }

    @Test
    @DisplayName("Sin encabezado Bearer devuelve null")
    void returnsNullWithoutBearerHeader() {
        assertNull(tokenService.getBearerTokenFrom(requestWithAuthorization(null)));
        assertNull(tokenService.getBearerTokenFrom(requestWithAuthorization("Basic abc")));
    }

    private static HttpServletRequest requestWithAuthorization(String value) {
        var request = new MockHttpServletRequest();
        if (value != null) {
            request.addHeader("Authorization", value);
        }
        return request;
    }
}
