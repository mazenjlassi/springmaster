package com.springmaster.dto.topic;

import com.springmaster.enums.Difficulty;
import java.time.Instant;
import java.util.List;

public record TopicDetailResponse(
        Long id,
        String title,
        String slug,
        CategorySummary category,
        String shortExplanation,
        List<String> keyConcepts,
        List<String> importantAnnotations,
        String codeExample,
        List<String> commonMistakes,
        Difficulty difficulty,
        int estimatedMinutes,
        List<TopicDiagramResponse> diagrams,
        Instant createdAt,
        Instant updatedAt) {
}
