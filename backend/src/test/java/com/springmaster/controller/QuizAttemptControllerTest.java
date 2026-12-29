package com.springmaster.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.quiz.AnswerOptionView;
import com.springmaster.dto.quiz.CategoryScoreResponse;
import com.springmaster.dto.quiz.QuestionAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptSummaryResponse;
import com.springmaster.dto.quiz.QuizTopicRef;
import com.springmaster.dto.quiz.SubmitQuizRequest;
import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.enums.AttemptStatus;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import com.springmaster.exception.ConflictException;
import com.springmaster.exception.InvalidQuizSubmissionException;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.service.QuizAttemptService;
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

@WebMvcTest(QuizAttemptController.class)
@AutoConfigureMockMvc(addFilters = false)
class QuizAttemptControllerTest {

    private static final Instant STARTED_AT = Instant.parse("2026-03-01T10:00:00Z");
    private static final CategorySummary CATEGORY =
            new CategorySummary(3L, "Spring Security", "spring-security", "shield", "#6366f1");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuizAttemptService quizAttemptService;

    @Test
    void historyBindsPaginationAndReturnsSummaries() throws Exception {
        QuizAttemptSummaryResponse summary = new QuizAttemptSummaryResponse(
                11L,
                7L,
                "Spring Security Core Drill",
                "spring-security-core-drill",
                AttemptStatus.SUBMITTED,
                Difficulty.MEDIUM,
                20,
                true,
                1200,
                STARTED_AT,
                STARTED_AT.plusSeconds(600),
                600,
                15,
                5,
                new BigDecimal("75.00"),
                List.of(CATEGORY));
        when(quizAttemptService.listHistory(1, 5)).thenReturn(
                new PageResponse<>(List.of(summary), 1, 5, 6, 2, false, true));

        mockMvc.perform(get("/api/v1/quiz-attempts").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(11))
                .andExpect(jsonPath("$.content[0].quizTitle").value("Spring Security Core Drill"))
                .andExpect(jsonPath("$.content[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.content[0].scorePercent").value(75.0))
                .andExpect(jsonPath("$.content[0].categories[0].slug").value("spring-security"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        verify(quizAttemptService).listHistory(1, 5);
    }

    @Test
    void historyUsesDefaultPagination() throws Exception {
        when(quizAttemptService.listHistory(0, 10)).thenReturn(
                new PageResponse<>(List.of(), 0, 10, 0, 0, true, true));

        mockMvc.perform(get("/api/v1/quiz-attempts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        verify(quizAttemptService).listHistory(0, 10);
    }

    @Test
    void getReturnsRevealedAttempt() throws Exception {
        when(quizAttemptService.get(11L)).thenReturn(revealedAttempt(AttemptStatus.SUBMITTED));
        when(quizAttemptService.get(12L)).thenReturn(inProgressAttempt());

        mockMvc.perform(get("/api/v1/quiz-attempts/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.correctCount").value(1))
                .andExpect(jsonPath("$.incorrectCount").value(0))
                .andExpect(jsonPath("$.scorePercent").value(100.0))
                .andExpect(jsonPath("$.questions[0].correct").value(true))
                .andExpect(jsonPath("$.questions[0].explanation").value("Because the filter runs first."))
                .andExpect(jsonPath("$.questions[0].correctOptionIds[0]").value(1001))
                .andExpect(jsonPath("$.questions[0].selectedOptionIds[0]").value(1001))
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true))
                .andExpect(jsonPath("$.questions[0].options[0].explanation").value("DelegatingFilterProxy bridges servlet and Spring."))
                .andExpect(jsonPath("$.categoryBreakdown[0].slug").value("spring-security"))
                .andExpect(jsonPath("$.categoryBreakdown[0].scorePercent").value(100.0))
                .andExpect(jsonPath("$.suggestedTopics").isEmpty());

        mockMvc.perform(get("/api/v1/quiz-attempts/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.questions[0].correct").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correctOptionIds").doesNotExist())
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist())
                .andExpect(jsonPath("$.categoryBreakdown").isEmpty())
                .andExpect(jsonPath("$.suggestedTopics").isEmpty());
    }

    @Test
    void getReturnsNotFoundErrorBody() throws Exception {
        when(quizAttemptService.get(999L)).thenThrow(new ResourceNotFoundException("Quiz attempt", 999L));

        mockMvc.perform(get("/api/v1/quiz-attempts/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Quiz attempt not found: 999"))
                .andExpect(jsonPath("$.path").value("/api/v1/quiz-attempts/999"));
    }

    @Test
    void submitBindsAnswersAndReturnsGradedAttempt() throws Exception {
        when(quizAttemptService.submit(eq(11L), any(SubmitQuizRequest.class)))
                .thenReturn(revealedAttempt(AttemptStatus.SUBMITTED));

        mockMvc.perform(post("/api/v1/quiz-attempts/11/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answers":[
                                  {"questionId":101,"selectedOptionIds":[1001]},
                                  {"questionId":102}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.questions[0].correct").value(true))
                .andExpect(jsonPath("$.questions[0].explanation").exists())
                .andExpect(jsonPath("$.categoryBreakdown[0].correct").value(1));

        ArgumentCaptor<SubmitQuizRequest> captor = ArgumentCaptor.forClass(SubmitQuizRequest.class);
        verify(quizAttemptService).submit(eq(11L), captor.capture());
        SubmitQuizRequest request = captor.getValue();
        assertThat(request.answers()).hasSize(2);
        assertThat(request.answers().get(0).questionId()).isEqualTo(101L);
        assertThat(request.answers().get(0).selectedOptionIds()).containsExactly(1001L);
        assertThat(request.answers().get(1).questionId()).isEqualTo(102L);
        assertThat(request.answers().get(1).selection()).isEmpty();
    }

    @Test
    void submitRejectsMissingOrInvalidAnswersBody() throws Exception {
        mockMvc.perform(post("/api/v1/quiz-attempts/11/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.answers").exists());

        mockMvc.perform(post("/api/v1/quiz-attempts/11/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"selectedOptionIds\":[1]}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors['answers[0].questionId']").exists());
    }

    @Test
    void submitMapsConflictAndInvalidSubmissionErrors() throws Exception {
        when(quizAttemptService.submit(eq(11L), any(SubmitQuizRequest.class)))
                .thenThrow(new ConflictException("Quiz attempt 11 has already been submitted"));
        when(quizAttemptService.submit(eq(12L), any(SubmitQuizRequest.class)))
                .thenThrow(new InvalidQuizSubmissionException("Option 999 does not belong to question 101"));

        mockMvc.perform(post("/api/v1/quiz-attempts/11/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Quiz attempt 11 has already been submitted"))
                .andExpect(jsonPath("$.path").value("/api/v1/quiz-attempts/11/submit"));

        mockMvc.perform(post("/api/v1/quiz-attempts/12/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":101,\"selectedOptionIds\":[999]}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Option 999 does not belong to question 101"));
    }

    private QuizAttemptResponse revealedAttempt(AttemptStatus status) {
        return new QuizAttemptResponse(
                11L,
                7L,
                "Spring Security Core Drill",
                "spring-security-core-drill",
                status,
                Difficulty.MEDIUM,
                1,
                true,
                1200,
                STARTED_AT,
                STARTED_AT.plusSeconds(90),
                STARTED_AT.plusSeconds(1200),
                90,
                1,
                0,
                new BigDecimal("100.00"),
                List.of(CATEGORY),
                List.of(new QuestionAttemptResponse(
                        101L,
                        0,
                        QuestionType.MULTIPLE_CHOICE,
                        Difficulty.MEDIUM,
                        "Which filter delegates to the security chain?",
                        null,
                        new QuizTopicRef(10L, "Security Filter Chain", "security-filter-chain"),
                        CATEGORY,
                        "Because the filter runs first.",
                        true,
                        new BigDecimal("1.00"),
                        STARTED_AT.plusSeconds(90),
                        List.of(1001L),
                        List.of(1001L),
                        List.of(
                                new AnswerOptionView(
                                        1001L, "A", "DelegatingFilterProxy", true,
                                        "DelegatingFilterProxy bridges servlet and Spring."),
                                new AnswerOptionView(1002L, "B", "DispatcherServlet", false, "It runs after security.")))),
                List.of(new CategoryScoreResponse(
                        3L, "Spring Security", "spring-security", 1, 1, new BigDecimal("100.00"))),
                List.of());
    }

    private QuizAttemptResponse inProgressAttempt() {
        return new QuizAttemptResponse(
                12L,
                null,
                null,
                null,
                AttemptStatus.IN_PROGRESS,
                null,
                1,
                true,
                60,
                STARTED_AT,
                null,
                STARTED_AT.plusSeconds(60),
                null,
                0,
                0,
                new BigDecimal("0.00"),
                List.of(CATEGORY),
                List.of(new QuestionAttemptResponse(
                        101L,
                        0,
                        QuestionType.MULTIPLE_CHOICE,
                        Difficulty.MEDIUM,
                        "Which filter delegates to the security chain?",
                        null,
                        new QuizTopicRef(10L, "Security Filter Chain", "security-filter-chain"),
                        CATEGORY,
                        null,
                        null,
                        null,
                        null,
                        List.of(),
                        null,
                        List.of(
                                new AnswerOptionView(1001L, "A", "DelegatingFilterProxy", null, null),
                                new AnswerOptionView(1002L, "B", "DispatcherServlet", null, null)))),
                List.of(),
                List.of());
    }
}
