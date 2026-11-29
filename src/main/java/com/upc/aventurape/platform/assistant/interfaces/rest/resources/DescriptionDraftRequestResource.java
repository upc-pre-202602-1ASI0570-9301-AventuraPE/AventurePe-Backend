package com.upc.aventurape.platform.assistant.interfaces.rest.resources;

public record DescriptionDraftRequestResource(String nameActivity, String notes, Integer timeDuration,
                                              Integer cantPeople, Integer cost) {
}
