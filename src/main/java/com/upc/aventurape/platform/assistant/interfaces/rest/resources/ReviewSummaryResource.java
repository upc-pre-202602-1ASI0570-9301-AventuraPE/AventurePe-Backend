package com.upc.aventurape.platform.assistant.interfaces.rest.resources;

import java.util.List;

public record ReviewSummaryResource(boolean aiGenerated, int reviewCount, Double averageRating, String summary,
                                    List<String> highlights, List<String> concerns, String idealFor) {
}
