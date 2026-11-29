package com.upc.aventurape.platform.assistant.interfaces.rest.resources;

/**
 * @param description texto sugerido (null si hubo un error)
 * @param message     mensaje para mostrar al usuario cuando no se pudo generar
 */
public record DescriptionDraftResource(String description, String message) {
}
