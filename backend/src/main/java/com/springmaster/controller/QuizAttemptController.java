package com.springmaster.controller;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptSummaryResponse;
import com.springmaster.dto.quiz.SubmitQuizRequest;
import com.springmaster.service.QuizAttemptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quiz-attempts")
@Tag(name = "Quiz Attempts", description = "In-progress quiz sessions, submission grading and attempt history")
public class QuizAttemptController {

    private final QuizAttemptService quizAttemptService;

    public QuizAttemptController(QuizAttemptService quizAttemptService) {
        this.quizAttemptService = quizAttemptService;
    }

    @GetMapping
    @Operation(summary = "List the current user's quiz attempts, newest first")
    public PageResponse<QuizAttemptSummaryResponse> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return quizAttemptService.listHistory(page, size);
    }

    @GetMapping("/{attemptId}")
    @Operation(summary = "Get a quiz attempt; submitted attempts include correct answers, explanations and breakdowns")
    public QuizAttemptResponse get(@PathVariable Long attemptId) {
        return quizAttemptService.get(attemptId);
    }

    @PostMapping("/{attemptId}/submit")
    @Operation(summary = "Submit answers for grading; timed attempts past their deadline are graded as EXPIRED")
    public QuizAttemptResponse submit(
            @PathVariable Long attemptId, @Valid @RequestBody SubmitQuizRequest request) {
        return quizAttemptService.submit(attemptId, request);
    }
}
