package com.springmaster.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.quiz.AnswerSubmission;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptSummaryResponse;
import com.springmaster.dto.quiz.StartQuizRequest;
import com.springmaster.dto.quiz.SubmitQuizRequest;
import com.springmaster.entity.AnswerOption;
import com.springmaster.entity.Category;
import com.springmaster.entity.Question;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.QuizAttempt;
import com.springmaster.entity.Topic;
import com.springmaster.entity.User;
import com.springmaster.enums.AttemptStatus;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import com.springmaster.exception.ConflictException;
import com.springmaster.exception.InvalidQuizSubmissionException;
import com.springmaster.exception.InvalidRequestException;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.QuizMapper;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.QuestionRepository;
import com.springmaster.repository.QuizAttemptRepository;
import com.springmaster.repository.QuizRepository;
import com.springmaster.repository.UserRepository;
import com.springmaster.security.CurrentUserService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class QuizAttemptServiceTest {

    private static final Instant START = Instant.parse("2026-03-01T10:00:00Z");
    private static final long USER_ID = 42L;

    @Mock
    private QuizRepository quizRepository;

    @Mock
    private QuizAttemptRepository quizAttemptRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CurrentUserService currentUserService;

    private MutableClock clock;
    private QuizAttemptService service;

    private Category category;
    private Topic filterTopic;
    private Topic methodTopic;
    private Question singleChoiceQuestion;
    private Question partialMultiSelectQuestion;
    private Question fullMultiSelectQuestion;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        service = new QuizAttemptService(
                quizRepository,
                quizAttemptRepository,
                questionRepository,
                categoryRepository,
                userRepository,
                currentUserService,
                new QuizMapper(),
                clock);

        category = category(3L, "Spring Security", "spring-security");
        filterTopic = topic(10L, category, "Security Filter Chain", "security-filter-chain");
        methodTopic = topic(11L, category, "Method Security", "method-security");
        singleChoiceQuestion = question(
                1L, filterTopic, QuestionType.MULTIPLE_CHOICE, "Single choice statement", "Single choice explanation",
                option(11L, "A", "Correct", true, "A is right"),
                option(12L, "B", "Wrong", false, "B is wrong"),
                option(13L, "C", "Also wrong", false, "C is wrong"));
        partialMultiSelectQuestion = question(
                2L, filterTopic, QuestionType.MULTIPLE_SELECT, "Multi select statement", "Multi select explanation",
                option(21L, "A", "First correct", true, "A is right"),
                option(22L, "B", "Second correct", true, "B is right"),
                option(23L, "C", "Wrong", false, "C is wrong"));
        fullMultiSelectQuestion = question(
                3L, methodTopic, QuestionType.MULTIPLE_SELECT, "Second multi select statement", "Second explanation",
                option(31L, "A", "Correct one", true, "A is right"),
                option(32L, "B", "Correct two", true, "B is right"),
                option(33L, "C", "Wrong", false, "C is wrong"));
    }

    // ---------------------------------------------------------------- start

    @Test
    void startGeneratesTimedAttemptFromCustomFilters() {
        User user = User.builder().id(USER_ID).username("demo").build();
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        when(categoryRepository.findAllById(Set.of(3L))).thenReturn(List.of(category));
        List<Question> pool = List.of(singleChoiceQuestion, partialMultiSelectQuestion, fullMultiSelectQuestion);
        when(questionRepository.findAll(any(Specification.class))).thenReturn(pool);
        when(quizAttemptRepository.save(any(QuizAttempt.class))).thenAnswer(invocation -> {
            QuizAttempt saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        StartQuizRequest request = new StartQuizRequest(
                null,
                Set.of(3L),
                Difficulty.HARD,
                Set.of(QuestionType.MULTIPLE_SELECT, QuestionType.CODE_OUTPUT),
                2,
                true,
                120);

        QuizAttemptResponse response = service.start(request);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.quizId()).isNull();
        assertThat(response.quizTitle()).isNull();
        assertThat(response.status()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(response.difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(response.questionCount()).isEqualTo(2);
        assertThat(response.timed()).isTrue();
        assertThat(response.timeLimitSeconds()).isEqualTo(120);
        assertThat(response.startedAt()).isEqualTo(START);
        assertThat(response.submittedAt()).isNull();
        assertThat(response.expiresAt()).isEqualTo(START.plusSeconds(120));
        assertThat(response.durationSeconds()).isNull();
        assertThat(response.categories()).extracting("slug").containsExactly("spring-security");
        assertThat(response.categoryBreakdown()).isEmpty();
        assertThat(response.suggestedTopics()).isEmpty();
        assertThat(response.questions()).hasSize(2);
        assertThat(response.questions()).allSatisfy(question -> {
            assertThat(question.explanation()).isNull();
            assertThat(question.correct()).isNull();
            assertThat(question.points()).isNull();
            assertThat(question.answeredAt()).isNull();
            assertThat(question.correctOptionIds()).isNull();
            assertThat(question.selectedOptionIds()).isEmpty();
            assertThat(question.options()).isNotEmpty();
            assertThat(question.options()).allSatisfy(option -> {
                assertThat(option.id()).isNotNull();
                assertThat(option.correct()).isNull();
                assertThat(option.explanation()).isNull();
            });
        });

        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(quizAttemptRepository).save(captor.capture());
        QuizAttempt saved = captor.getValue();
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getQuiz()).isNull();
        assertThat(saved.getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(saved.getDifficulty()).isEqualTo(Difficulty.HARD);
        assertThat(saved.getQuestionCount()).isEqualTo(2);
        assertThat(saved.getTotalQuestions()).isEqualTo(2);
        assertThat(saved.isTimed()).isTrue();
        assertThat(saved.getTimeLimitSeconds()).isEqualTo(120);
        assertThat(saved.getStartedAt()).isEqualTo(START);
        assertThat(saved.getQuestionAttempts()).hasSize(2);
        assertThat(saved.getQuestionAttempts())
                .extracting(questionAttempt -> questionAttempt.getPosition())
                .containsExactly(0, 1);
        assertThat(saved.getQuestionAttempts())
                .allSatisfy(questionAttempt -> {
                    assertThat(questionAttempt.isCorrect()).isFalse();
                    assertThat(questionAttempt.getPoints()).isEqualByComparingTo("0.00");
                    assertThat(questionAttempt.getQuizAttempt()).isSameAs(saved);
                });
    }

    @Test
    void startFromPresetInheritsDefaults() {
        stubCurrentUser();
        Quiz preset = preset(7L, category, Difficulty.MEDIUM, 5, true, 300, true);
        when(quizRepository.findDetailedById(7L)).thenReturn(Optional.of(preset));
        when(categoryRepository.findAllById(Set.of(3L))).thenReturn(List.of(category));
        when(questionRepository.findAll(any(Specification.class)))
                .thenReturn(List.of(singleChoiceQuestion, partialMultiSelectQuestion, fullMultiSelectQuestion));

        QuizAttemptResponse response = service.start(
                new StartQuizRequest(7L, null, null, null, null, null, null));

        assertThat(response.quizId()).isEqualTo(7L);
        assertThat(response.quizTitle()).isEqualTo("Spring Security Drill");
        assertThat(response.quizSlug()).isEqualTo("spring-security-drill");
        assertThat(response.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(response.questionCount()).isEqualTo(3);
        assertThat(response.timed()).isTrue();
        assertThat(response.timeLimitSeconds()).isEqualTo(300);
        assertThat(response.expiresAt()).isEqualTo(START.plusSeconds(300));
        assertThat(response.questions()).hasSize(3);
        assertThat(response.categories()).extracting("id").containsExactly(3L);

        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(quizAttemptRepository).save(captor.capture());
        assertThat(captor.getValue().getQuiz()).isSameAs(preset);
        assertThat(captor.getValue().getQuestionCount()).isEqualTo(3);
        assertThat(captor.getValue().getTotalQuestions()).isEqualTo(3);
    }

    @Test
    void startRequestFieldsOverridePresetDefaults() {
        stubCurrentUser();
        Quiz preset = preset(7L, category, Difficulty.MEDIUM, 5, true, 300, true);
        when(quizRepository.findDetailedById(7L)).thenReturn(Optional.of(preset));
        when(categoryRepository.findAllById(Set.of(3L))).thenReturn(List.of(category));
        when(questionRepository.findAll(any(Specification.class)))
                .thenReturn(List.of(singleChoiceQuestion, partialMultiSelectQuestion));

        StartQuizRequest request = new StartQuizRequest(
                7L,
                null,
                Difficulty.HARD,
                Set.of(QuestionType.MULTIPLE_CHOICE),
                1,
                false,
                999);

        QuizAttemptResponse response = service.start(request);

        assertThat(response.difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(response.questionCount()).isEqualTo(1);
        assertThat(response.timed()).isFalse();
        assertThat(response.timeLimitSeconds()).isNull();
        assertThat(response.expiresAt()).isNull();
    }

    @Test
    void startRejectsEmptyQuestionPool() {
        stubCurrentUser();
        when(categoryRepository.findAllById(Set.of(3L))).thenReturn(List.of(category));
        when(questionRepository.findAll(any(Specification.class))).thenReturn(List.of());

        StartQuizRequest request = new StartQuizRequest(
                null, Set.of(3L), null, null, 5, false, null);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("No questions match the selected quiz configuration");
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void startRejectsInterviewQuestionType() {
        stubCurrentUser();
        StartQuizRequest request = new StartQuizRequest(
                null, null, null, Set.of(QuestionType.INTERVIEW), 5, false, null);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("INTERVIEW");
        verifyNoInteractions(questionRepository, quizAttemptRepository);
    }

    @Test
    void startRejectsUnknownCategoryIds() {
        stubCurrentUser();
        when(categoryRepository.findAllById(Set.of(99L))).thenReturn(List.of());

        StartQuizRequest request = new StartQuizRequest(
                null, Set.of(99L), null, null, 5, false, null);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Unknown category id(s): [99]");
        verifyNoInteractions(questionRepository, quizAttemptRepository);
    }

    @Test
    void startRejectsMissingPreset() {
        stubCurrentUser();
        when(quizRepository.findDetailedById(404L)).thenReturn(Optional.empty());

        StartQuizRequest request = new StartQuizRequest(404L, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Quiz not found: 404");
        verifyNoInteractions(questionRepository, quizAttemptRepository);
    }

    @Test
    void startRejectsInactivePreset() {
        stubCurrentUser();
        Quiz inactive = preset(8L, category, null, 5, false, null, false);
        when(quizRepository.findDetailedById(8L)).thenReturn(Optional.of(inactive));

        StartQuizRequest request = new StartQuizRequest(8L, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Quiz not found: 8");
        verifyNoInteractions(questionRepository, quizAttemptRepository);
    }

    @Test
    void startRejectsTimeLimitOutsideSupportedRange() {
        stubCurrentUser();
        StartQuizRequest request = new StartQuizRequest(
                null, null, null, null, 1, true, 10);

        assertThatThrownBy(() -> service.start(request))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Time limit must be between 30 and 10800 seconds");
        verifyNoInteractions(questionRepository, quizAttemptRepository);
    }

    @Test
    void startDefaultsTimedLimitToSecondsPerQuestion() {
        stubCurrentUser();
        when(questionRepository.findAll(any(Specification.class)))
                .thenReturn(List.of(singleChoiceQuestion, partialMultiSelectQuestion));

        QuizAttemptResponse response = service.start(
                new StartQuizRequest(null, null, null, null, 2, true, null));

        assertThat(response.timed()).isTrue();
        assertThat(response.timeLimitSeconds()).isEqualTo(120);
        assertThat(response.expiresAt()).isEqualTo(START.plusSeconds(120));
    }

    // ---------------------------------------------------------------- submit

    @Test
    void submitGradesUsingExactSetMatchAndBuildsReview() {
        clock.setInstant(START.plusSeconds(42));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L,
                List.of(singleChoiceQuestion, partialMultiSelectQuestion, fullMultiSelectQuestion),
                true,
                300,
                START,
                AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        SubmitQuizRequest request = new SubmitQuizRequest(List.of(
                new AnswerSubmission(1L, List.of(11L)),
                new AnswerSubmission(2L, List.of(21L)),
                new AnswerSubmission(3L, List.of(31L, 32L))));

        QuizAttemptResponse response = service.submit(100L, request);

        assertThat(response.status()).isEqualTo(AttemptStatus.SUBMITTED);
        assertThat(response.submittedAt()).isEqualTo(START.plusSeconds(42));
        assertThat(response.durationSeconds()).isEqualTo(42);
        assertThat(response.correctCount()).isEqualTo(2);
        assertThat(response.incorrectCount()).isEqualTo(1);
        assertThat(response.scorePercent()).isEqualByComparingTo("66.67");
        assertThat(response.expiresAt()).isEqualTo(START.plusSeconds(300));

        assertThat(response.questions()).hasSize(3);
        var first = response.questions().get(0);
        assertThat(first.position()).isZero();
        assertThat(first.correct()).isTrue();
        assertThat(first.points()).isEqualByComparingTo("1.00");
        assertThat(first.answeredAt()).isEqualTo(START.plusSeconds(42));
        assertThat(first.selectedOptionIds()).containsExactly(11L);
        assertThat(first.correctOptionIds()).containsExactly(11L);
        assertThat(first.explanation()).isEqualTo("Single choice explanation");
        assertThat(first.options()).extracting(option -> option.correct()).containsExactly(true, false, false);
        assertThat(first.options()).extracting(option -> option.explanation())
                .containsExactly("A is right", "B is wrong", "C is wrong");

        var second = response.questions().get(1);
        assertThat(second.correct()).isFalse();
        assertThat(second.points()).isEqualByComparingTo("0.00");
        assertThat(second.answeredAt()).isEqualTo(START.plusSeconds(42));
        assertThat(second.selectedOptionIds()).containsExactly(21L);
        assertThat(second.correctOptionIds()).containsExactly(21L, 22L);
        assertThat(second.explanation()).isEqualTo("Multi select explanation");

        var third = response.questions().get(2);
        assertThat(third.correct()).isTrue();
        assertThat(third.points()).isEqualByComparingTo("1.00");
        assertThat(third.selectedOptionIds()).containsExactly(31L, 32L);
        assertThat(third.correctOptionIds()).containsExactly(31L, 32L);

        assertThat(response.categoryBreakdown()).hasSize(1);
        var categoryScore = response.categoryBreakdown().get(0);
        assertThat(categoryScore.categoryId()).isEqualTo(3L);
        assertThat(categoryScore.name()).isEqualTo("Spring Security");
        assertThat(categoryScore.slug()).isEqualTo("spring-security");
        assertThat(categoryScore.total()).isEqualTo(3);
        assertThat(categoryScore.correct()).isEqualTo(2);
        assertThat(categoryScore.scorePercent()).isEqualByComparingTo("66.67");

        assertThat(response.suggestedTopics()).hasSize(1);
        var suggestion = response.suggestedTopics().get(0);
        assertThat(suggestion.topicId()).isEqualTo(10L);
        assertThat(suggestion.title()).isEqualTo("Security Filter Chain");
        assertThat(suggestion.slug()).isEqualTo("security-filter-chain");
        assertThat(suggestion.categorySlug()).isEqualTo("spring-security");
        assertThat(suggestion.missedQuestions()).isEqualTo(1);

        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(quizAttemptRepository).save(captor.capture());
        QuizAttempt saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(AttemptStatus.SUBMITTED);
        assertThat(saved.getCorrectCount()).isEqualTo(2);
        assertThat(saved.getIncorrectCount()).isEqualTo(1);
        assertThat(saved.getScorePercent()).isEqualByComparingTo("66.67");
        assertThat(saved.getQuestionAttempts().get(1).getSelectedOptions())
                .extracting(AnswerOption::getId)
                .containsExactly(21L);
        assertThat(saved.getQuestionAttempts().get(0).getPoints()).isEqualByComparingTo("1.00");
        assertThat(saved.getQuestionAttempts().get(1).getPoints()).isEqualByComparingTo("0.00");
    }

    @Test
    void submitTreatsUnansweredAndEmptySelectionsAsIncorrect() {
        clock.setInstant(START.plusSeconds(10));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L,
                List.of(singleChoiceQuestion, partialMultiSelectQuestion),
                false,
                null,
                START,
                AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        SubmitQuizRequest request = new SubmitQuizRequest(List.of(new AnswerSubmission(2L, List.of())));

        QuizAttemptResponse response = service.submit(100L, request);

        assertThat(response.status()).isEqualTo(AttemptStatus.SUBMITTED);
        assertThat(response.correctCount()).isZero();
        assertThat(response.incorrectCount()).isEqualTo(2);
        assertThat(response.scorePercent()).isEqualByComparingTo("0.00");
        assertThat(response.durationSeconds()).isEqualTo(10);
        assertThat(response.questions()).allSatisfy(question -> {
            assertThat(question.correct()).isFalse();
            assertThat(question.points()).isEqualByComparingTo("0.00");
            assertThat(question.answeredAt()).isNull();
            assertThat(question.selectedOptionIds()).isEmpty();
            assertThat(question.correctOptionIds()).isNotEmpty();
            assertThat(question.explanation()).isNotBlank();
        });
        assertThat(response.suggestedTopics()).hasSize(1);
        assertThat(response.suggestedTopics().get(0).missedQuestions()).isEqualTo(2);
        assertThat(response.categoryBreakdown().get(0).scorePercent()).isEqualByComparingTo("0.00");
        verify(quizAttemptRepository).save(attempt);
    }

    @Test
    void submitRejectsInvalidAnswerPayloadsWithoutSaving() {
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion, partialMultiSelectQuestion), false, null, START, AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(
                List.of(new AnswerSubmission(1L, List.of(999L))))))
                .isInstanceOf(InvalidQuizSubmissionException.class)
                .hasMessage("Option 999 does not belong to question 1");

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(
                List.of(new AnswerSubmission(999L, List.of(11L))))))
                .isInstanceOf(InvalidQuizSubmissionException.class)
                .hasMessage("Question 999 is not part of this quiz attempt");

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(List.of(
                new AnswerSubmission(1L, List.of(11L)),
                new AnswerSubmission(1L, List.of(12L))))))
                .isInstanceOf(InvalidQuizSubmissionException.class)
                .hasMessage("Duplicate answer for question 1");

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(
                List.of(new AnswerSubmission(1L, Arrays.asList(11L, null))))))
                .isInstanceOf(InvalidQuizSubmissionException.class)
                .hasMessage("Selected option ids must not contain null values");

        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void submitRejectsAlreadySubmittedAttempt() {
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion), true, 60, START, AttemptStatus.SUBMITTED);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(List.of())))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Quiz attempt 100 has already been submitted");
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void submitRejectsExpiredStatusAttempt() {
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion), true, 60, START, AttemptStatus.EXPIRED);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.submit(100L, new SubmitQuizRequest(List.of())))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Quiz attempt 100 has already been submitted");
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void submitPastDeadlineFinalizesAsExpiredWithCappedDuration() {
        clock.setInstant(START.plusSeconds(90));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion), true, 60, START, AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        QuizAttemptResponse response = service.submit(
                100L, new SubmitQuizRequest(List.of(new AnswerSubmission(1L, List.of(11L)))));

        assertThat(response.status()).isEqualTo(AttemptStatus.EXPIRED);
        assertThat(response.submittedAt()).isEqualTo(START.plusSeconds(90));
        assertThat(response.durationSeconds()).isEqualTo(60);
        assertThat(response.correctCount()).isEqualTo(1);
        assertThat(response.incorrectCount()).isZero();
        assertThat(response.scorePercent()).isEqualByComparingTo("100.00");
        assertThat(response.questions().get(0).correct()).isTrue();
        assertThat(response.questions().get(0).explanation()).isNotBlank();
        verify(quizAttemptRepository).save(attempt);
    }

    // ---------------------------------------------------------------- get

    @Test
    void getMarksExpiredInProgressAttemptAsExpiredAndRevealsResult() {
        clock.setInstant(START.plusSeconds(61));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L,
                List.of(singleChoiceQuestion, partialMultiSelectQuestion),
                true,
                60,
                START,
                AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        QuizAttemptResponse response = service.get(100L);

        assertThat(response.status()).isEqualTo(AttemptStatus.EXPIRED);
        assertThat(response.submittedAt()).isEqualTo(START.plusSeconds(61));
        assertThat(response.durationSeconds()).isEqualTo(60);
        assertThat(response.correctCount()).isZero();
        assertThat(response.incorrectCount()).isEqualTo(2);
        assertThat(response.scorePercent()).isEqualByComparingTo("0.00");
        assertThat(response.expiresAt()).isEqualTo(START.plusSeconds(60));
        assertThat(response.questions()).allSatisfy(question -> {
            assertThat(question.correct()).isFalse();
            assertThat(question.explanation()).isNotBlank();
            assertThat(question.correctOptionIds()).isNotEmpty();
            assertThat(question.selectedOptionIds()).isEmpty();
        });
        assertThat(response.categoryBreakdown()).hasSize(1);
        assertThat(response.suggestedTopics()).hasSize(1);
        verify(quizAttemptRepository).save(attempt);
    }

    @Test
    void getKeepsTimedAttemptInProgressAtExactDeadline() {
        clock.setInstant(START.plusSeconds(60));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion), true, 60, START, AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        QuizAttemptResponse response = service.get(100L);

        assertThat(response.status()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(response.submittedAt()).isNull();
        assertThat(response.questions().get(0).explanation()).isNull();
        assertThat(response.questions().get(0).correct()).isNull();
        assertThat(response.questions().get(0).options().get(0).correct()).isNull();
        assertThat(response.categoryBreakdown()).isEmpty();
        assertThat(response.suggestedTopics()).isEmpty();
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void getKeepsUntimedAttemptInProgressRegardlessOfAge() {
        clock.setInstant(START.plusSeconds(86_400));
        stubCurrentUser();
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion), false, null, START, AttemptStatus.IN_PROGRESS);
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.of(attempt));

        QuizAttemptResponse response = service.get(100L);

        assertThat(response.status()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(response.timed()).isFalse();
        assertThat(response.timeLimitSeconds()).isNull();
        assertThat(response.expiresAt()).isNull();
        assertThat(response.questions().get(0).correctOptionIds()).isNull();
        verify(quizAttemptRepository, never()).save(any());
    }

    @Test
    void getRejectsAttemptOwnedByAnotherUser() {
        stubCurrentUser();
        when(quizAttemptRepository.findDetailedByIdAndUserId(100L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(100L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Quiz attempt not found: 100");
        verify(quizAttemptRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- history

    @Test
    void listHistoryRejectsInvalidPagination() {
        assertThatThrownBy(() -> service.listHistory(-1, 10))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Page index must be zero or positive");
        assertThatThrownBy(() -> service.listHistory(0, 0))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Page size must be between 1 and 50");
        assertThatThrownBy(() -> service.listHistory(0, 51))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Page size must be between 1 and 50");
        verifyNoInteractions(currentUserService, quizAttemptRepository);
    }

    @Test
    void listHistoryUsesNewestFirstPagingAndMapsSummaries() {
        stubCurrentUser();
        Quiz preset = preset(7L, category, Difficulty.MEDIUM, 5, true, 300, true);
        QuizAttempt attempt = attempt(
                100L, List.of(singleChoiceQuestion, partialMultiSelectQuestion), true, 300, START, AttemptStatus.SUBMITTED);
        attempt.setQuiz(preset);
        attempt.setCategories(new HashSet<>(Set.of(category)));
        attempt.setCorrectCount(1);
        attempt.setIncorrectCount(1);
        attempt.setScorePercent(new BigDecimal("50.00"));
        attempt.setSubmittedAt(START.plusSeconds(45));
        attempt.setDurationSeconds(45);
        when(quizAttemptRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(attempt), PageRequest.of(1, 20), 42));

        PageResponse<QuizAttemptSummaryResponse> page = service.listHistory(1, 20);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(quizAttemptRepository).findByUserId(eq(USER_ID), captor.capture());
        Pageable used = captor.getValue();
        assertThat(used.getPageNumber()).isEqualTo(1);
        assertThat(used.getPageSize()).isEqualTo(20);
        assertThat(used.getSort().toList())
                .extracting(order -> order.getProperty() + ":" + order.getDirection())
                .containsExactly("startedAt:DESC", "id:DESC");

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalElements()).isEqualTo(42);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.first()).isFalse();
        assertThat(page.last()).isFalse();
        assertThat(page.content()).hasSize(1);
        QuizAttemptSummaryResponse summary = page.content().get(0);
        assertThat(summary.id()).isEqualTo(100L);
        assertThat(summary.quizId()).isEqualTo(7L);
        assertThat(summary.quizTitle()).isEqualTo("Spring Security Drill");
        assertThat(summary.quizSlug()).isEqualTo("spring-security-drill");
        assertThat(summary.status()).isEqualTo(AttemptStatus.SUBMITTED);
        assertThat(summary.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(summary.questionCount()).isEqualTo(2);
        assertThat(summary.timed()).isTrue();
        assertThat(summary.timeLimitSeconds()).isEqualTo(300);
        assertThat(summary.startedAt()).isEqualTo(START);
        assertThat(summary.submittedAt()).isEqualTo(START.plusSeconds(45));
        assertThat(summary.durationSeconds()).isEqualTo(45);
        assertThat(summary.correctCount()).isEqualTo(1);
        assertThat(summary.incorrectCount()).isEqualTo(1);
        assertThat(summary.scorePercent()).isEqualByComparingTo("50.00");
        assertThat(summary.categories()).extracting(categorySummary -> categorySummary.slug())
                .containsExactly("spring-security");
    }

    // ---------------------------------------------------------------- helpers

    private void stubCurrentUser() {
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
    }

    private Category category(long id, String name, String slug) {
        return Category.builder()
                .id(id)
                .name(name)
                .slug(slug)
                .icon("icon")
                .color("#123456")
                .displayOrder((int) id)
                .build();
    }

    private Topic topic(long id, Category category, String title, String slug) {
        return Topic.builder()
                .id(id)
                .category(category)
                .title(title)
                .slug(slug)
                .difficulty(Difficulty.MEDIUM)
                .displayOrder((int) id)
                .build();
    }

    private Question question(
            long id,
            Topic topic,
            QuestionType type,
            String statement,
            String explanation,
            AnswerOption... options) {
        Question question = Question.builder()
                .id(id)
                .topic(topic)
                .type(type)
                .difficulty(Difficulty.MEDIUM)
                .statement(statement)
                .explanation(explanation)
                .build();
        int displayOrder = 1;
        for (AnswerOption option : options) {
            option.setDisplayOrder(displayOrder++);
            question.addOption(option);
        }
        return question;
    }

    private AnswerOption option(long id, String key, String text, boolean correct, String explanation) {
        return AnswerOption.builder()
                .id(id)
                .optionKey(key)
                .text(text)
                .correct(correct)
                .explanation(explanation)
                .build();
    }

    private Quiz preset(
            long id,
            Category category,
            Difficulty difficulty,
            int questionCount,
            boolean timed,
            Integer timeLimitSeconds,
            boolean active) {
        return Quiz.builder()
                .id(id)
                .title("Spring Security Drill")
                .slug("spring-security-drill")
                .description("Preset description")
                .category(category)
                .difficulty(difficulty)
                .questionCount(questionCount)
                .timed(timed)
                .timeLimitSeconds(timeLimitSeconds)
                .active(active)
                .build();
    }

    private QuizAttempt attempt(
            long id,
            List<Question> questions,
            boolean timed,
            Integer timeLimitSeconds,
            Instant startedAt,
            AttemptStatus status) {
        QuizAttempt attempt = QuizAttempt.builder()
                .id(id)
                .user(User.builder().id(USER_ID).username("demo").build())
                .difficulty(Difficulty.MEDIUM)
                .questionCount(questions.size())
                .timed(timed)
                .timeLimitSeconds(timeLimitSeconds)
                .status(status)
                .startedAt(startedAt)
                .correctCount(0)
                .incorrectCount(0)
                .totalQuestions(questions.size())
                .scorePercent(new BigDecimal("0.00"))
                .categories(new HashSet<>())
                .build();
        int position = 0;
        for (Question question : questions) {
            attempt.addQuestionAttempt(com.springmaster.entity.QuestionAttempt.builder()
                    .question(question)
                    .position(position++)
                    .correct(false)
                    .points(new BigDecimal("0.00"))
                    .build());
        }
        return attempt;
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void setInstant(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
