package com.springmaster.config;

import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import java.util.List;

public record SeedQuestion(
        String topicSlug,
        QuestionType type,
        Difficulty difficulty,
        String statement,
        String codeSnippet,
        String explanation,
        List<SeedAnswerOption> options) {
}
