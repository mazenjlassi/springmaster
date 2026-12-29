package com.springmaster.dto.quiz;

import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.enums.Difficulty;
import java.util.List;

public record QuizResponse(
        Long id,
        String title,
        String slug,
        String description,
        CategorySummary category,
        Difficulty difficulty,
        int questionCount,
        boolean timed,
        Integer timeLimitSeconds,
        List<QuizTopicRef> topics) {
}
