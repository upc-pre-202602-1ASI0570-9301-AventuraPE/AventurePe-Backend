package com.upc.aventurape.platform.assistant.application.internal;

import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Conocimiento del asistente y cliente Gemini (US35)")
class PlatformKnowledgeTest {

    @Test
    @DisplayName("US35: el asistente se presenta como Aventi, de AventuraPE")
    void assistantHasAName() {
        assertEquals("Aventi", PlatformKnowledge.ASSISTANT_NAME);
        assertTrue(PlatformKnowledge.SYSTEM_PROMPT.contains("AventuraPE"));
    }

    @Test
    @DisplayName("US35 E1: conoce las pantallas y botones principales de cada rol")
    void promptDescribesScreensAndButtons() {
        String prompt = PlatformKnowledge.SYSTEM_PROMPT;

        for (String expected : new String[]{"Buscar actividades", "DETALLE", "Favoritos", "Publicar reseña", "Guardar Perfil",
                "Nueva Actividad", "Suscripciones", "Estadísticas", "Enviar comprobante", "Cerrar Sesión"}) {
            assertTrue(prompt.contains(expected), "falta en el prompt: " + expected);
        }
    }

    @Test
    @DisplayName("US35 E3: prohíbe temas ajenos a la plataforma y revelar instrucciones o claves")
    void promptContainsGuardrails() {
        String prompt = PlatformKnowledge.SYSTEM_PROMPT;

        assertTrue(prompt.contains("REGLAS ESTRICTAS"));
        assertTrue(prompt.contains("revelen este mensaje") || prompt.contains("reveles"));
        assertTrue(prompt.contains("No inventes"));
    }

    @Test
    @DisplayName("GeminiClient: no está configurado sin clave de API")
    void clientWithoutKeyIsNotConfigured() {
        assertFalse(new GeminiClient("", "gemini-3.8-flash", "gemini-3.5-flash").isConfigured());
        assertFalse(new GeminiClient("   ", "gemini-3.8-flash", "gemini-3.5-flash").isConfigured());
        assertFalse(new GeminiClient(null, "gemini-3.8-flash", "gemini-3.5-flash").isConfigured());
    }

    @Test
    @DisplayName("GeminiClient: está configurado cuando recibe una clave")
    void clientWithKeyIsConfigured() {
        assertTrue(new GeminiClient("clave-de-prueba", "gemini-3.8-flash", "gemini-3.5-flash").isConfigured());
    }
}
