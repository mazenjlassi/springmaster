package com.springmaster.dto.quiz;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AnswerSubmission(
        @NotNull Long questionId,
        List<Long> selectedOptionIds) {

    public List<Long> selection() {
        return selectedOptionIds == null ? List.of() : selectedOptionIds;
    }
}
