package com.springmaster.config;

import com.springmaster.enums.Difficulty;
import java.util.List;

public record SeedQuiz(
        String title,
        String slug,
        String description,
        String categorySlug,
        Difficulty difficulty,
        Integer questionCount,
        Boolean timed,
        Integer timeLimitSeconds,
        List<String> topicSlugs) {
}
