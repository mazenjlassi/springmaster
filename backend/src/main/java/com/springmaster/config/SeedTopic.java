package com.springmaster.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.springmaster.enums.Difficulty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedTopic(
        String title,
        String slug,
        Difficulty difficulty,
        int estimatedMinutes,
        int displayOrder,
        String shortExplanation,
        List<String> keyConcepts,
        List<String> importantAnnotations,
        String codeExample,
        List<String> commonMistakes,
        List<SeedDiagram> diagrams) {
}
