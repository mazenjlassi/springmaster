package com.springmaster.dto.quiz;

import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuestionAttemptResponse(
        Long questionId,
        int position,
        QuestionType type,
        Difficulty difficulty,
        String statement,
        String codeSnippet,
        QuizTopicRef topic,
        CategorySummary category,
        String explanation,
        Boolean correct,
        BigDecimal points,
        Instant answeredAt,
        List<Long> selectedOptionIds,
        List<Long> correctOptionIds,
        List<AnswerOptionView> options) {
}
