package com.springmaster.mapper;

import com.springmaster.dto.quiz.AnswerOptionView;
import com.springmaster.dto.quiz.CategoryScoreResponse;
import com.springmaster.dto.quiz.QuestionAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptResponse;
import com.springmaster.dto.quiz.QuizAttemptSummaryResponse;
import com.springmaster.dto.quiz.QuizResponse;
import com.springmaster.dto.quiz.QuizTopicRef;
import com.springmaster.dto.quiz.SuggestedTopicResponse;
import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.entity.AnswerOption;
import com.springmaster.entity.Category;
import com.springmaster.entity.Question;
import com.springmaster.entity.QuestionAttempt;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.QuizAttempt;
import com.springmaster.entity.Topic;
import com.springmaster.enums.AttemptStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class QuizMapper {

    public QuizResponse toQuizResponse(Quiz quiz) {
        Category category = quiz.getCategory();
        List<QuizTopicRef> topics = quiz.getTopics().stream()
                .sorted(Comparator.comparing(Topic::getDisplayOrder).thenComparing(Topic::getTitle))
                .map(this::toTopicRef)
                .toList();
        return new QuizResponse(
                quiz.getId(),
                quiz.getTitle(),
                quiz.getSlug(),
                quiz.getDescription(),
                category == null ? null : toCategorySummary(category),
                quiz.getDifficulty(),
                quiz.getQuestionCount(),
                quiz.isTimed(),
                quiz.getTimeLimitSeconds(),
                topics);
    }

    public QuizAttemptSummaryResponse toSummary(QuizAttempt attempt) {
        Quiz quiz = attempt.getQuiz();
        return new QuizAttemptSummaryResponse(
                attempt.getId(),
                quiz == null ? null : quiz.getId(),
                quiz == null ? null : quiz.getTitle(),
                quiz == null ? null : quiz.getSlug(),
                attempt.getStatus(),
                attempt.getDifficulty(),
                attempt.getQuestionCount(),
                attempt.isTimed(),
                attempt.getTimeLimitSeconds(),
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                attempt.getDurationSeconds(),
                attempt.getCorrectCount(),
                attempt.getIncorrectCount(),
                attempt.getScorePercent(),
                attempt.getCategories().stream()
                        .sorted(Comparator.comparing(Category::getDisplayOrder).thenComparing(Category::getName))
                        .map(this::toCategorySummary)
                        .toList());
    }

    public QuizAttemptResponse toAttemptResponse(QuizAttempt attempt, boolean revealAnswers) {
        if (revealAnswers && attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Answers cannot be revealed while an attempt is in progress");
        }
        Quiz quiz = attempt.getQuiz();
        List<QuestionAttemptResponse> questions = attempt.getQuestionAttempts().stream()
                .sorted(Comparator.comparingInt(QuestionAttempt::getPosition))
                .map(qa -> toQuestionAttempt(qa, revealAnswers))
                .toList();
        List<CategorySummary> categories = attempt.getCategories().stream()
                .sorted(Comparator.comparing(Category::getDisplayOrder).thenComparing(Category::getName))
                .map(this::toCategorySummary)
                .toList();
        Instant expiresAt = attempt.isTimed() && attempt.getTimeLimitSeconds() != null
                ? attempt.getStartedAt().plusSeconds(attempt.getTimeLimitSeconds())
                : null;
        return new QuizAttemptResponse(
                attempt.getId(),
                quiz == null ? null : quiz.getId(),
                quiz == null ? null : quiz.getTitle(),
                quiz == null ? null : quiz.getSlug(),
                attempt.getStatus(),
                attempt.getDifficulty(),
                attempt.getQuestionCount(),
                attempt.isTimed(),
                attempt.getTimeLimitSeconds(),
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                expiresAt,
                attempt.getDurationSeconds(),
                attempt.getCorrectCount(),
                attempt.getIncorrectCount(),
                attempt.getScorePercent(),
                categories,
                questions,
                revealAnswers ? buildBreakdown(attempt) : List.of(),
                revealAnswers ? buildSuggestedTopics(attempt) : List.of());
    }

    private QuestionAttemptResponse toQuestionAttempt(QuestionAttempt questionAttempt, boolean revealAnswers) {
        Question question = questionAttempt.getQuestion();
        Topic topic = question.getTopic();
        Category category = topic.getCategory();
        List<AnswerOption> orderedOptions = question.getOptions();
        List<AnswerOptionView> options = orderedOptions.stream()
                .map(option -> new AnswerOptionView(
                        option.getId(),
                        option.getOptionKey(),
                        option.getText(),
                        revealAnswers ? option.isCorrect() : null,
                        revealAnswers ? option.getExplanation() : null))
                .toList();
        List<Long> correctOptionIds = revealAnswers
                ? orderedOptions.stream().filter(AnswerOption::isCorrect).map(AnswerOption::getId).sorted().toList()
                : null;
        List<Long> selectedOptionIds = revealAnswers
                ? questionAttempt.getSelectedOptions().stream().map(AnswerOption::getId).sorted().toList()
                : List.of();
        return new QuestionAttemptResponse(
                question.getId(),
                questionAttempt.getPosition(),
                question.getType(),
                question.getDifficulty(),
                question.getStatement(),
                question.getCodeSnippet(),
                toTopicRef(topic),
                toCategorySummary(category),
                revealAnswers ? question.getExplanation() : null,
                revealAnswers ? questionAttempt.isCorrect() : null,
                revealAnswers ? questionAttempt.getPoints() : null,
                revealAnswers ? questionAttempt.getAnsweredAt() : null,
                selectedOptionIds,
                correctOptionIds,
                options);
    }

    private List<CategoryScoreResponse> buildBreakdown(QuizAttempt attempt) {
        Map<Long, Breakdown> byCategory = new LinkedHashMap<>();
        attempt.getQuestionAttempts().stream()
                .sorted(Comparator.comparingInt(QuestionAttempt::getPosition))
                .forEach(qa -> {
                    Category category = qa.getQuestion().getTopic().getCategory();
                    Breakdown breakdown = byCategory.computeIfAbsent(category.getId(), id -> new Breakdown(category));
                    breakdown.total++;
                    if (qa.isCorrect()) {
                        breakdown.correct++;
                    }
                });
        return byCategory.values().stream()
                .sorted(Comparator.comparingInt((Breakdown b) -> b.category.getDisplayOrder())
                        .thenComparing(b -> b.category.getName()))
                .map(b -> new CategoryScoreResponse(
                        b.category.getId(),
                        b.category.getName(),
                        b.category.getSlug(),
                        b.total,
                        b.correct,
                        percent(b.correct, b.total)))
                .toList();
    }

    private List<SuggestedTopicResponse> buildSuggestedTopics(QuizAttempt attempt) {
        Map<Long, TopicMisses> byTopic = new LinkedHashMap<>();
        attempt.getQuestionAttempts().stream()
                .filter(qa -> !qa.isCorrect())
                .forEach(qa -> {
                    Topic topic = qa.getQuestion().getTopic();
                    byTopic.computeIfAbsent(topic.getId(), id -> new TopicMisses(topic)).missed++;
                });
        return byTopic.values().stream()
                .sorted(Comparator.comparingInt((TopicMisses m) -> m.missed).reversed()
                        .thenComparing(m -> m.topic.getTitle()))
                .map(m -> new SuggestedTopicResponse(
                        m.topic.getId(),
                        m.topic.getTitle(),
                        m.topic.getSlug(),
                        m.topic.getCategory().getSlug(),
                        m.missed))
                .toList();
    }

    private QuizTopicRef toTopicRef(Topic topic) {
        return new QuizTopicRef(topic.getId(), topic.getTitle(), topic.getSlug());
    }

    private CategorySummary toCategorySummary(Category category) {
        return new CategorySummary(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getIcon(),
                category.getColor());
    }

    private BigDecimal percent(int part, int total) {
        if (total == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100L).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private static final class Breakdown {
        private final Category category;
        private int total;
        private int correct;

        private Breakdown(Category category) {
            this.category = category;
        }
    }

    private static final class TopicMisses {
        private final Topic topic;
        private int missed;

        private TopicMisses(Topic topic) {
            this.topic = topic;
        }
    }
}
