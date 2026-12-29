package com.springmaster.dto.quiz;

public record SuggestedTopicResponse(
        Long topicId,
        String title,
        String slug,
        String categorySlug,
        int missedQuestions) {
}
