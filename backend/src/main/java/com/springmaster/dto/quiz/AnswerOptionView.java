package com.springmaster.dto.quiz;

/**
 * An answer option exposed to the quiz taker. {@code correct} and {@code explanation} stay null
 * until the attempt is submitted so the client never receives grading data early.
 */
public record AnswerOptionView(
        Long id,
        String key,
        String text,
        Boolean correct,
        String explanation) {
}
