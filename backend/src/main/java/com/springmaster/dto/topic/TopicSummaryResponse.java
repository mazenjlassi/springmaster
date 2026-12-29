package com.springmaster.dto.topic;

import com.springmaster.enums.Difficulty;

public record TopicSummaryResponse(
        Long id,
        String title,
        String slug,
        Long categoryId,
        String categoryName,
        String categorySlug,
        String categoryIcon,
        String categoryColor,
        Difficulty difficulty,
        int estimatedMinutes,
        String shortExplanation,
        int diagramCount,
        int displayOrder) {
}
