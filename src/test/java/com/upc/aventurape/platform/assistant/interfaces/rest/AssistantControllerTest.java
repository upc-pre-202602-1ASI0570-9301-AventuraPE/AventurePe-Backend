package com.upc.aventurape.platform.assistant.interfaces.rest;

import com.upc.aventurape.platform.assistant.application.internal.AssistantService;
import com.upc.aventurape.platform.assistant.infrastructure.gemini.GeminiClient;
import com.upc.aventurape.platform.assistant.interfaces.rest.resources.ChatRequestResource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AssistantController - chat del asistente virtual (US35)")
class AssistantControllerTest {

    @Mock
    private AssistantService assistantService;

    private AssistantController controller;

    @BeforeEach
    void setUp() {
        controller = new AssistantController(assistantService);
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("lucia_vargas", "n/a", "ROLE_ADVENTUROUS"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private ChatRequestResource request(String message) {
        return new ChatRequestResource(message, "/buscar", List.of());
    }

    @Test
    @DisplayName("US35 E1: con una consulta válida responde 200 con la respuesta del asistente")
    void validQuestionReturnsReply() {
        when(assistantService.isConfigured()).thenReturn(true);
        when(assistantService.reply(anyLong(), anyCollection(), eq("/buscar"), eq("¿Qué hace Favoritos?"), anyList()))
                .thenReturn("Reúne tus actividades favoritas.");

        var response = controller.chat(request("¿Qué hace Favoritos?"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Reúne tus actividades favoritas.", response.getBody().reply());
    }

    @Test
    @DisplayName("US35: envía al servicio el rol del usuario autenticado")
    void passesAuthoritiesOfTheAuthenticatedUser() {
        when(assistantService.isConfigured()).thenReturn(true);
        when(assistantService.reply(anyLong(), anyCollection(), any(), any(), anyList())).thenReturn("ok");

        controller.chat(request("hola"));

        verify(assistantService).reply(anyLong(), eq(List.of("ROLE_ADVENTUROUS")), eq("/buscar"), eq("hola"), anyList());
    }

    @Test
    @DisplayName("US35: un mensaje vacío responde 400 y no consulta al asistente")
    void blankMessageIsRejected() {
        var response = controller.chat(request("   "));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(assistantService, never()).reply(anyLong(), anyCollection(), any(), any(), anyList());
    }

    @Test
    @DisplayName("US35: una solicitud sin mensaje responde 400")
    void nullMessageIsRejected() {
        assertEquals(HttpStatus.BAD_REQUEST, controller.chat(request(null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.chat(null).getStatusCode());
    }

    @Test
    @DisplayName("US35: un mensaje de más de 500 caracteres responde 400")
    void tooLongMessageIsRejected() {
        var response = controller.chat(request("a".repeat(AssistantService.MAX_MESSAGE_CHARS + 1)));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().reply().contains("muy largo"));
    }

    @Test
    @DisplayName("US35: si falta la clave de Gemini responde 503")
    void notConfiguredReturnsServiceUnavailable() {
        when(assistantService.isConfigured()).thenReturn(false);

        var response = controller.chat(request("hola"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    @DisplayName("US35: al superar el límite de consultas responde 429")
    void rateLimitReturnsTooManyRequests() {
        when(assistantService.isConfigured()).thenReturn(true);
        when(assistantService.reply(anyLong(), anyCollection(), any(), any(), anyList()))
                .thenThrow(new AssistantService.RateLimitExceededException());

        var response = controller.chat(request("hola"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
    }

    @Test
    @DisplayName("US35 E3: si el servicio de IA no responde, devuelve 502 con un mensaje amable")
    void geminiDownReturnsBadGateway() {
        when(assistantService.isConfigured()).thenReturn(true);
        when(assistantService.reply(anyLong(), anyCollection(), any(), any(), anyList()))
                .thenThrow(new GeminiClient.GeminiUnavailableException("caído", new RuntimeException()));

        var response = controller.chat(request("hola"));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
        assertTrue(response.getBody().reply().contains("Inténtalo de nuevo"));
    }

    @Test
    @DisplayName("US35: ignora los elementos nulos del historial recibido")
    void nullHistoryItemsAreIgnored() {
        when(assistantService.isConfigured()).thenReturn(true);
        when(assistantService.reply(anyLong(), anyCollection(), any(), any(), anyList())).thenReturn("ok");
        var history = new java.util.ArrayList<ChatRequestResource.HistoryItemResource>();
        history.add(null);
        history.add(new ChatRequestResource.HistoryItemResource("user", null));
        history.add(new ChatRequestResource.HistoryItemResource("user", "hola"));

        controller.chat(new ChatRequestResource("¿y ahora?", "/", history));

        verify(assistantService).reply(anyLong(), anyCollection(), eq("/"), eq("¿y ahora?"),
                eq(List.of(new AssistantService.HistoryItem("user", "hola"))));
    }
}
