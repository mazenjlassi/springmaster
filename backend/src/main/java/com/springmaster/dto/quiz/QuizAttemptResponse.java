package com.springmaster.dto.quiz;

import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.enums.AttemptStatus;
import com.springmaster.enums.Difficulty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuizAttemptResponse(
        Long id,
        Long quizId,
        String quizTitle,
        String quizSlug,
        AttemptStatus status,
        Difficulty difficulty,
        int questionCount,
        boolean timed,
        Integer timeLimitSeconds,
        Instant startedAt,
        Instant submittedAt,
        Instant expiresAt,
        Integer durationSeconds,
        int correctCount,
        int incorrectCount,
        BigDecimal scorePercent,
        List<CategorySummary> categories,
        List<QuestionAttemptResponse> questions,
        List<CategoryScoreResponse> categoryBreakdown,
        List<SuggestedTopicResponse> suggestedTopics) {
}
