package com.springmaster.dto.quiz;

import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;

/**
 * Configuration for a generated quiz attempt. When {@code quizId} references a preset, any non-null
 * field overrides that preset's default while null fields inherit it.
 */
public record StartQuizRequest(
        Long quizId,
        Set<Long> categoryIds,
        Difficulty difficulty,
        Set<QuestionType> questionTypes,
        @Min(1) @Max(100) Integer questionCount,
        Boolean timed,
        @Min(30) @Max(10800) Integer timeLimitSeconds) {
}
