package com.springmaster.service;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.quiz.AnswerSubmission;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptSummaryResponse;
import com.springmaster.dto.quiz.StartQuizRequest;
import com.springmaster.dto.quiz.SubmitQuizRequest;
import com.springmaster.entity.AnswerOption;
import com.springmaster.entity.Category;
import com.springmaster.entity.Question;
import com.springmaster.entity.QuestionAttempt;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.QuizAttempt;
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
import com.springmaster.repository.QuestionSpecifications;
import com.springmaster.repository.QuizAttemptRepository;
import com.springmaster.repository.QuizRepository;
import com.springmaster.repository.UserRepository;
import com.springmaster.security.CurrentUserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class QuizAttemptService {

    static final int MAX_PAGE_SIZE = 50;
    static final int MIN_TIME_LIMIT_SECONDS = 30;
    static final int MAX_TIME_LIMIT_SECONDS = 10_800;
    static final int DEFAULT_QUESTIONS = 10;
    static final int DEFAULT_SECONDS_PER_QUESTION = 60;
    private static final BigDecimal ONE_POINT = BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_POINTS = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final QuizRepository quizRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final QuestionRepository questionRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final QuizMapper quizMapper;
    private final Clock clock;

    public QuizAttemptService(
            QuizRepository quizRepository,
            QuizAttemptRepository quizAttemptRepository,
            QuestionRepository questionRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            CurrentUserService currentUserService,
            QuizMapper quizMapper,
            Clock clock) {
        this.quizRepository = quizRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.questionRepository = questionRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.quizMapper = quizMapper;
        this.clock = clock;
    }

    @Transactional
    public QuizAttemptResponse start(StartQuizRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.getReferenceById(userId);
        Instant now = Instant.now(clock);

        Quiz preset = null;
        if (request.quizId() != null) {
            preset = quizRepository.findDetailedById(request.quizId())
                    .filter(Quiz::isActive)
                    .orElseThrow(() -> new ResourceNotFoundException("Quiz", request.quizId()));
        }

        Set<Long> categoryIds = resolveCategoryIds(request, preset);
        List<Category> categories = validateCategories(categoryIds);
        Difficulty difficulty = request.difficulty() != null
                ? request.difficulty()
                : preset == null ? null : preset.getDifficulty();
        Set<QuestionType> questionTypes = normalizeQuestionTypes(request.questionTypes());
        int requestedCount = resolveQuestionCount(request, preset);
        boolean timed = request.timed() != null ? request.timed() : preset != null && preset.isTimed();
        Integer timeLimitSeconds = resolveTimeLimit(request, preset, timed, requestedCount);

        List<Question> candidates = new ArrayList<>(
                questionRepository.findAll(QuestionSpecifications.matching(categoryIds, difficulty, questionTypes)));
        if (candidates.isEmpty()) {
            throw new InvalidRequestException("No questions match the selected quiz configuration");
        }
        Collections.shuffle(candidates);
        List<Question> selected = candidates.subList(0, Math.min(requestedCount, candidates.size()));

        QuizAttempt attempt = QuizAttempt.builder()
                .user(user)
                .quiz(preset)
                .difficulty(difficulty)
                .questionCount(selected.size())
                .timed(timed)
                .timeLimitSeconds(timeLimitSeconds)
                .status(AttemptStatus.IN_PROGRESS)
                .startedAt(now)
                .correctCount(0)
                .incorrectCount(0)
                .totalQuestions(selected.size())
                .scorePercent(ZERO_POINTS)
                .categories(new HashSet<>(categories))
                .build();
        int position = 0;
        for (Question question : selected) {
            attempt.addQuestionAttempt(QuestionAttempt.builder()
                    .question(question)
                    .position(position++)
                    .correct(false)
                    .points(ZERO_POINTS)
                    .build());
        }
        quizAttemptRepository.save(attempt);
        return quizMapper.toAttemptResponse(attempt, false);
    }

    @Transactional
    public QuizAttemptResponse get(Long attemptId) {
        Long userId = currentUserService.getCurrentUserId();
        QuizAttempt attempt = loadOwnedAttempt(attemptId, userId);
        Instant now = Instant.now(clock);
        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS && isExpired(attempt, now)) {
            finalizeAttempt(attempt, Map.of(), now, AttemptStatus.EXPIRED);
        }
        return quizMapper.toAttemptResponse(attempt, attempt.getStatus() != AttemptStatus.IN_PROGRESS);
    }

    @Transactional
    public QuizAttemptResponse submit(Long attemptId, SubmitQuizRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        QuizAttempt attempt = loadOwnedAttempt(attemptId, userId);
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new ConflictException("Quiz attempt " + attemptId + " has already been submitted");
        }
        Map<Long, Set<Long>> answers = parseAnswers(attempt, request.answers());
        Instant now = Instant.now(clock);
        AttemptStatus finalStatus = isExpired(attempt, now) ? AttemptStatus.EXPIRED : AttemptStatus.SUBMITTED;
        finalizeAttempt(attempt, answers, now, finalStatus);
        return quizMapper.toAttemptResponse(attempt, true);
    }

    public PageResponse<QuizAttemptSummaryResponse> listHistory(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("Page index must be zero or positive");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Long userId = currentUserService.getCurrentUserId();
        Pageable pageable = PageRequest.of(page, size, Sort.by(
                Sort.Order.desc("startedAt"),
                Sort.Order.desc("id")));
        Page<QuizAttempt> attempts = quizAttemptRepository.findByUserId(userId, pageable);
        return PageResponse.from(attempts.map(quizMapper::toSummary));
    }

    private QuizAttempt loadOwnedAttempt(Long attemptId, Long userId) {
        return quizAttemptRepository.findDetailedByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz attempt", attemptId));
    }

    private Set<Long> resolveCategoryIds(StartQuizRequest request, Quiz preset) {
        Set<Long> requested = request.categoryIds();
        if (requested != null && !requested.isEmpty()) {
            if (requested.stream().anyMatch(java.util.Objects::isNull)) {
                throw new InvalidRequestException("Category ids must not contain null values");
            }
            return new LinkedHashSet<>(requested);
        }
        if (preset != null && preset.getCategory() != null) {
            return Set.of(preset.getCategory().getId());
        }
        return Set.of();
    }

    private List<Category> validateCategories(Set<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return List.of();
        }
        List<Category> found = categoryRepository.findAllById(categoryIds);
        if (found.size() != categoryIds.size()) {
            Set<Long> foundIds = found.stream().map(Category::getId).collect(Collectors.toSet());
            List<Long> missing = categoryIds.stream().filter(id -> !foundIds.contains(id)).sorted().toList();
            throw new InvalidRequestException("Unknown category id(s): " + missing);
        }
        return found;
    }

    private Set<QuestionType> normalizeQuestionTypes(Set<QuestionType> requested) {
        if (requested == null || requested.isEmpty()) {
            return null;
        }
        if (requested.stream().anyMatch(java.util.Objects::isNull)) {
            throw new InvalidRequestException("Question types must not contain null values");
        }
        if (requested.contains(QuestionType.INTERVIEW)) {
            throw new InvalidRequestException("INTERVIEW questions belong to interview practice, not auto-graded quizzes");
        }
        return Set.copyOf(requested);
    }

    private int resolveQuestionCount(StartQuizRequest request, Quiz preset) {
        int count = request.questionCount() != null
                ? request.questionCount()
                : preset != null ? preset.getQuestionCount() : DEFAULT_QUESTIONS;
        if (count < 1 || count > 100) {
            throw new InvalidRequestException("Question count must be between 1 and 100");
        }
        return count;
    }

    private Integer resolveTimeLimit(StartQuizRequest request, Quiz preset, boolean timed, int questionCount) {
        if (!timed) {
            return null;
        }
        Integer limit = request.timeLimitSeconds();
        if (limit == null && preset != null) {
            limit = preset.getTimeLimitSeconds();
        }
        if (limit == null) {
            limit = questionCount * DEFAULT_SECONDS_PER_QUESTION;
        }
        if (limit < MIN_TIME_LIMIT_SECONDS || limit > MAX_TIME_LIMIT_SECONDS) {
            throw new InvalidRequestException("Time limit must be between " + MIN_TIME_LIMIT_SECONDS
                    + " and " + MAX_TIME_LIMIT_SECONDS + " seconds");
        }
        return limit;
    }

    private Map<Long, Set<Long>> parseAnswers(QuizAttempt attempt, List<AnswerSubmission> answers) {
        Map<Long, QuestionAttempt> byQuestionId = attempt.getQuestionAttempts().stream()
                .collect(Collectors.toMap(qa -> qa.getQuestion().getId(), qa -> qa));
        Map<Long, Set<Long>> parsed = new HashMap<>();
        for (AnswerSubmission answer : answers) {
            QuestionAttempt questionAttempt = byQuestionId.get(answer.questionId());
            if (questionAttempt == null) {
                throw new InvalidQuizSubmissionException(
                        "Question " + answer.questionId() + " is not part of this quiz attempt");
            }
            if (parsed.containsKey(answer.questionId())) {
                throw new InvalidQuizSubmissionException(
                        "Duplicate answer for question " + answer.questionId());
            }
            Set<Long> validOptionIds = questionAttempt.getQuestion().getOptions().stream()
                    .map(AnswerOption::getId)
                    .collect(Collectors.toSet());
            Set<Long> selected = new LinkedHashSet<>();
            for (Long optionId : answer.selection()) {
                if (optionId == null) {
                    throw new InvalidQuizSubmissionException("Selected option ids must not contain null values");
                }
                if (!validOptionIds.contains(optionId)) {
                    throw new InvalidQuizSubmissionException(
                            "Option " + optionId + " does not belong to question " + answer.questionId());
                }
                selected.add(optionId);
            }
            parsed.put(answer.questionId(), selected);
        }
        return parsed;
    }

    private boolean isExpired(QuizAttempt attempt, Instant now) {
        if (!attempt.isTimed() || attempt.getTimeLimitSeconds() == null) {
            return false;
        }
        Instant deadline = attempt.getStartedAt().plusSeconds(attempt.getTimeLimitSeconds());
        return now.isAfter(deadline);
    }

    private void finalizeAttempt(
            QuizAttempt attempt, Map<Long, Set<Long>> answers, Instant now, AttemptStatus finalStatus) {
        int correctCount = 0;
        for (QuestionAttempt questionAttempt : attempt.getQuestionAttempts()) {
            Question question = questionAttempt.getQuestion();
            Set<Long> selectedIds = answers.getOrDefault(question.getId(), Set.of());
            List<AnswerOption> options = question.getOptions();
            Set<Long> correctIds = options.stream()
                    .filter(AnswerOption::isCorrect)
                    .map(AnswerOption::getId)
                    .collect(Collectors.toSet());
            Set<AnswerOption> selectedOptions = options.stream()
                    .filter(option -> selectedIds.contains(option.getId()))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            questionAttempt.getSelectedOptions().clear();
            questionAttempt.getSelectedOptions().addAll(selectedOptions);
            boolean correct = !selectedIds.isEmpty() && selectedIds.equals(correctIds);
            questionAttempt.setCorrect(correct);
            questionAttempt.setPoints(correct ? ONE_POINT : ZERO_POINTS);
            questionAttempt.setAnsweredAt(selectedIds.isEmpty() ? null : now);
            if (correct) {
                correctCount++;
            }
        }

        int total = attempt.getQuestionAttempts().size();
        int incorrectCount = total - correctCount;
        BigDecimal scorePercent = total == 0
                ? ZERO_POINTS
                : BigDecimal.valueOf(correctCount * 100L)
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        long elapsed = Math.max(0, Duration.between(attempt.getStartedAt(), now).getSeconds());
        if (attempt.isTimed() && attempt.getTimeLimitSeconds() != null) {
            elapsed = Math.min(elapsed, attempt.getTimeLimitSeconds());
        }
        int durationSeconds = (int) Math.min(elapsed, Integer.MAX_VALUE);

        attempt.setCorrectCount(correctCount);
        attempt.setIncorrectCount(incorrectCount);
        attempt.setScorePercent(scorePercent);
        attempt.setStatus(finalStatus);
        attempt.setSubmittedAt(now);
        attempt.setDurationSeconds(durationSeconds);
        quizAttemptRepository.save(attempt);
    }
}
