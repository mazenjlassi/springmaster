package com.springmaster.controller;

import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizResponse;
import com.springmaster.dto.quiz.StartQuizRequest;
import com.springmaster.service.QuizAttemptService;
import com.springmaster.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quizzes")
@Tag(name = "Quizzes", description = "Quiz presets and quiz attempt generation")
public class QuizController {

    private final QuizService quizService;
    private final QuizAttemptService quizAttemptService;

    public QuizController(QuizService quizService, QuizAttemptService quizAttemptService) {
        this.quizService = quizService;
        this.quizAttemptService = quizAttemptService;
    }

    @GetMapping
    @Operation(summary = "List active quiz presets")
    public List<QuizResponse> list() {
        return quizService.listActive();
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get an active quiz preset by slug")
    public QuizResponse getBySlug(@PathVariable String slug) {
        return quizService.getBySlug(slug);
    }

    @PostMapping("/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Generate a new randomized quiz attempt from a preset or custom filters")
    public QuizAttemptResponse start(@Valid @RequestBody StartQuizRequest request) {
        return quizAttemptService.start(request);
    }
}
