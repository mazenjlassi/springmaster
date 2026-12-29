package com.springmaster.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.springmaster.dto.quiz.AnswerOptionView;
import com.springmaster.dto.quiz.QuestionAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizResponse;
import com.springmaster.dto.quiz.QuizTopicRef;
import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.enums.AttemptStatus;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.service.QuizAttemptService;
import com.springmaster.service.QuizService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(QuizController.class)
@AutoConfigureMockMvc(addFilters = false)
class QuizControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuizService quizService;

    @MockitoBean
    private QuizAttemptService quizAttemptService;

    @Test
    void listReturnsActivePresets() throws Exception {
        CategorySummary category = new CategorySummary(3L, "Spring Security", "spring-security", "shield", "#6366f1");
        QuizResponse quiz = new QuizResponse(
                7L,
                "Spring Security Core Drill",
                "spring-security-core-drill",
                "Filter chain through CSRF",
                category,
                Difficulty.MEDIUM,
                20,
                true,
                1200,
                List.of(new QuizTopicRef(10L, "Security Filter Chain", "security-filter-chain")));
        when(quizService.listActive()).thenReturn(List.of(quiz));

        mockMvc.perform(get("/api/v1/quizzes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].slug").value("spring-security-core-drill"))
                .andExpect(jsonPath("$[0].category.slug").value("spring-security"))
                .andExpect(jsonPath("$[0].difficulty").value("MEDIUM"))
                .andExpect(jsonPath("$[0].questionCount").value(20))
                .andExpect(jsonPath("$[0].timed").value(true))
                .andExpect(jsonPath("$[0].timeLimitSeconds").value(1200))
                .andExpect(jsonPath("$[0].topics[0].slug").value("security-filter-chain"));
    }

    @Test
    void getBySlugReturnsPresetDetail() throws Exception {
        QuizResponse quiz = new QuizResponse(
                1L,
                "Spring Boot Essentials",
                "spring-boot-essentials",
                "Container basics",
                new CategorySummary(1L, "Spring Boot Fundamentals", "spring-boot-fundamentals", "leaf", "#22c55e"),
                null,
                15,
                true,
                900,
                List.of(new QuizTopicRef(2L, "Dependency Injection", "dependency-injection")));
        when(quizService.getBySlug("spring-boot-essentials")).thenReturn(quiz);

        mockMvc.perform(get("/api/v1/quizzes/spring-boot-essentials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring Boot Essentials"))
                .andExpect(jsonPath("$.timed").value(true))
                .andExpect(jsonPath("$.topics[0].slug").value("dependency-injection"))
                .andExpect(jsonPath("$.difficulty").doesNotExist());
    }

    @Test
    void getBySlugReturnsNotFoundErrorBody() throws Exception {
        when(quizService.getBySlug("nope")).thenThrow(new ResourceNotFoundException("Quiz", "nope"));

        mockMvc.perform(get("/api/v1/quizzes/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Quiz not found: nope"))
                .andExpect(jsonPath("$.path").value("/api/v1/quizzes/nope"));
    }

    @Test
    void startBindsConfigurationAndReturnsCreatedAttemptWithoutAnswers() throws Exception {
        Instant startedAt = Instant.parse("2026-03-01T10:00:00Z");
        QuizAttemptResponse attempt = new QuizAttemptResponse(
                11L,
                1L,
                "Spring Boot Essentials",
                "spring-boot-essentials",
                AttemptStatus.IN_PROGRESS,
                Difficulty.MEDIUM,
                5,
                true,
                300,
                startedAt,
                null,
                startedAt.plusSeconds(300),
                null,
                0,
                0,
                new BigDecimal("0.00"),
                List.of(),
                List.of(new QuestionAttemptResponse(
                        101L,
                        0,
                        QuestionType.MULTIPLE_CHOICE,
                        Difficulty.EASY,
                        "Question statement",
                        "class Demo {}",
                        new QuizTopicRef(2L, "Dependency Injection", "dependency-injection"),
                        new CategorySummary(1L, "Spring Boot Fundamentals", "spring-boot-fundamentals", "leaf", "#22c55e"),
                        null,
                        null,
                        null,
                        null,
                        List.of(),
                        null,
                        List.of(new AnswerOptionView(1001L, "A", "Option A", null, null)))),
                List.of(),
                List.of());
        when(quizAttemptService.start(any())).thenReturn(attempt);

        mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "quizId": 1,
                                  "difficulty": "MEDIUM",
                                  "questionTypes": ["MULTIPLE_CHOICE", "TRUE_FALSE"],
                                  "questionCount": 5,
                                  "timed": true,
                                  "timeLimitSeconds": 300
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.expiresAt").value("2026-03-01T10:05:00Z"))
                .andExpect(jsonPath("$.questions[0].questionId").value(101))
                .andExpect(jsonPath("$.questions[0].options[0].key").value("A"))
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correct").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correctOptionIds").doesNotExist())
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist());

        ArgumentCaptor<com.springmaster.dto.quiz.StartQuizRequest> captor =
                ArgumentCaptor.forClass(com.springmaster.dto.quiz.StartQuizRequest.class);
        verify(quizAttemptService).start(captor.capture());
        var request = captor.getValue();
        assertThat(request.quizId()).isEqualTo(1L);
        assertThat(request.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(request.questionTypes()).containsExactlyInAnyOrder(
                QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE);
        assertThat(request.questionCount()).isEqualTo(5);
        assertThat(request.timed()).isTrue();
        assertThat(request.timeLimitSeconds()).isEqualTo(300);
    }

    @Test
    void startRejectsInvalidConfigurationWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionCount\":0,\"timeLimitSeconds\":20}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.questionCount").exists())
                .andExpect(jsonPath("$.fieldErrors.timeLimitSeconds").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/quizzes/attempts"));
    }

    @Test
    void startMapsInvalidRequestExceptionToBadRequest() throws Exception {
        when(quizAttemptService.start(any()))
                .thenThrow(new com.springmaster.exception.InvalidRequestException(
                        "No questions match the selected quiz configuration"));

        mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryIds\":[99]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No questions match the selected quiz configuration"));
    }
}
