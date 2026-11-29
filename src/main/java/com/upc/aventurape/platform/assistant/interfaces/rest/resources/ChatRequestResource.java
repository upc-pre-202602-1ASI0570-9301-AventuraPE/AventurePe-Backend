package com.upc.aventurape.platform.assistant.interfaces.rest.resources;

import java.util.List;

public record ChatRequestResource(String message, String page, List<HistoryItemResource> history) {

    public record HistoryItemResource(String role, String text) {
    }
}
