package com.springmaster.dto.quiz;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SubmitQuizRequest(
        @NotNull List<@NotNull @Valid AnswerSubmission> answers) {
}
