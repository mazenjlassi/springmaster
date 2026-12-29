package com.springmaster.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.springmaster.entity.AnswerOption;
import com.springmaster.entity.Category;
import com.springmaster.entity.Question;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.Topic;
import com.springmaster.enums.QuestionType;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.QuestionRepository;
import com.springmaster.repository.QuizRepository;
import com.springmaster.repository.TopicRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent seeder for quiz presets and the question bank. Questions are matched by their unique
 * statement and presets by slug; existing rows are never overwritten.
 */
@Slf4j
@Component
@Order(20)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class QuizSeeder implements ApplicationRunner {

    private static final String QUESTIONS_PATTERN = "classpath*:seed/questions/*.yml";
    private static final String QUIZZES_LOCATION = "seed/quizzes.yml";

    private final QuestionRepository questionRepository;
    private final QuizRepository quizRepository;
    private final TopicRepository topicRepository;
    private final CategoryRepository categoryRepository;
    private final ResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final YAMLMapper yamlMapper = YAMLMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public QuizSeeder(
            QuestionRepository questionRepository,
            QuizRepository quizRepository,
            TopicRepository topicRepository,
            CategoryRepository categoryRepository) {
        this.questionRepository = questionRepository;
        this.quizRepository = quizRepository;
        this.topicRepository = topicRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        int questionsCreated = seedQuestions();
        int quizzesCreated = seedQuizzes();
        if (questionsCreated > 0 || quizzesCreated > 0) {
            log.info("Quiz seed complete: {} questions and {} quiz presets created", questionsCreated, quizzesCreated);
        }
    }

    private int seedQuestions() throws IOException {
        Resource[] resources = resourceResolver.getResources(QUESTIONS_PATTERN);
        Arrays.sort(resources, Comparator.comparing(Resource::getFilename));
        Set<String> batchStatements = new HashSet<>();
        int created = 0;

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            if (filename == null || !filename.endsWith(".yml")) {
                continue;
            }
            SeedQuestion[] questions;
            try (InputStream in = resource.getInputStream()) {
                questions = yamlMapper.readValue(in, SeedQuestion[].class);
            }
            for (SeedQuestion seed : questions) {
                validateQuestion(seed, filename);
                if (!batchStatements.add(seed.statement())) {
                    throw new IllegalStateException("Duplicate question statement in " + filename + ": " + seed.statement());
                }
                if (questionRepository.existsByStatement(seed.statement())) {
                    continue;
                }
                Topic topic = topicRepository.findBySlug(seed.topicSlug())
                        .orElseThrow(() -> new IllegalStateException(
                                "Question in " + filename + " references unknown topic slug: " + seed.topicSlug()));
                Question question = Question.builder()
                        .topic(topic)
                        .type(seed.type())
                        .difficulty(seed.difficulty())
                        .statement(seed.statement().trim())
                        .codeSnippet(normalizeCode(seed.codeSnippet()))
                        .explanation(seed.explanation().trim())
                        .build();
                int displayOrder = 1;
                for (SeedAnswerOption option : seed.options()) {
                    question.addOption(AnswerOption.builder()
                            .optionKey(option.key().trim())
                            .text(option.text().trim())
                            .correct(Boolean.TRUE.equals(option.correct()))
                            .explanation(option.explanation().trim())
                            .displayOrder(displayOrder++)
                            .build());
                }
                questionRepository.save(question);
                created++;
            }
        }
        return created;
    }

    private int seedQuizzes() throws IOException {
        SeedQuiz[] quizzes;
        try (InputStream in = resourceResolver.getResource("classpath:" + QUIZZES_LOCATION).getInputStream()) {
            quizzes = yamlMapper.readValue(in, SeedQuiz[].class);
        }
        Set<String> seenSlugs = new HashSet<>();
        int created = 0;
        for (SeedQuiz seed : quizzes) {
            validateQuiz(seed);
            if (!seenSlugs.add(seed.slug())) {
                throw new IllegalStateException("Duplicate quiz preset slug: " + seed.slug());
            }
            if (quizRepository.existsBySlug(seed.slug())) {
                continue;
            }
            Category category = null;
            if (seed.categorySlug() != null && !seed.categorySlug().isBlank()) {
                category = categoryRepository.findBySlug(seed.categorySlug())
                        .orElseThrow(() -> new IllegalStateException(
                                "Quiz preset " + seed.slug() + " references unknown category slug: " + seed.categorySlug()));
            }
            Set<Topic> topics = new LinkedHashSet<>();
            if (seed.topicSlugs() != null) {
                for (String topicSlug : seed.topicSlugs()) {
                    Topic topic = topicRepository.findBySlug(topicSlug)
                            .orElseThrow(() -> new IllegalStateException(
                                    "Quiz preset " + seed.slug() + " references unknown topic slug: " + topicSlug));
                    topics.add(topic);
                }
            }
            quizRepository.save(Quiz.builder()
                    .title(seed.title().trim())
                    .slug(seed.slug().trim())
                    .description(seed.description().trim())
                    .category(category)
                    .difficulty(seed.difficulty())
                    .questionCount(seed.questionCount())
                    .timed(Boolean.TRUE.equals(seed.timed()))
                    .timeLimitSeconds(Boolean.TRUE.equals(seed.timed()) ? seed.timeLimitSeconds() : null)
                    .active(true)
                    .topics(topics)
                    .build());
            created++;
        }
        return created;
    }

    private void validateQuestion(SeedQuestion seed, String filename) {
        String where = filename + " :: " + abbreviate(seed.statement());
        requireText(seed.topicSlug(), "topicSlug in " + where);
        if (seed.type() == null) {
            throw new IllegalStateException("Missing type in " + where);
        }
        if (seed.type() == QuestionType.INTERVIEW) {
            throw new IllegalStateException("Question bank must not contain INTERVIEW type (use interview_questions) in " + where);
        }
        if (seed.difficulty() == null) {
            throw new IllegalStateException("Missing difficulty in " + where);
        }
        requireText(seed.statement(), "statement in " + where);
        requireText(seed.explanation(), "explanation in " + where);
        if ((seed.type() == QuestionType.CODE_OUTPUT || seed.type() == QuestionType.FIND_BUG)
                && (seed.codeSnippet() == null || seed.codeSnippet().isBlank())) {
            throw new IllegalStateException("codeSnippet is required for " + seed.type() + " in " + where);
        }
        List<SeedAnswerOption> options = seed.options();
        if (options == null || options.size() < 2 || options.size() > 6) {
            throw new IllegalStateException("Each question needs 2 to 6 options in " + where);
        }
        Set<String> keys = new HashSet<>();
        long correctCount = 0;
        for (SeedAnswerOption option : options) {
            requireText(option.key(), "option key in " + where);
            if (!keys.add(option.key().trim())) {
                throw new IllegalStateException("Duplicate option key " + option.key() + " in " + where);
            }
            if (option.key().trim().length() > 2) {
                throw new IllegalStateException("Option key must be at most 2 characters in " + where);
            }
            requireText(option.text(), "option text in " + where);
            requireText(option.explanation(), "option explanation in " + where);
            if (option.explanation().trim().length() > 800) {
                throw new IllegalStateException("Option explanation exceeds 800 characters in " + where);
            }
            if (option.correct() == null) {
                throw new IllegalStateException("Missing correct flag for option " + option.key() + " in " + where);
            }
            if (option.correct()) {
                correctCount++;
            }
        }
        if (seed.type() == QuestionType.TRUE_FALSE) {
            if (options.size() != 2 || correctCount != 1) {
                throw new IllegalStateException("TRUE_FALSE requires exactly 2 options and 1 correct answer in " + where);
            }
        } else if (seed.type() == QuestionType.MULTIPLE_SELECT) {
            if (options.size() < 3 || correctCount < 2 || correctCount == options.size()) {
                throw new IllegalStateException("MULTIPLE_SELECT requires at least 3 options, 2 correct, and 1 incorrect in " + where);
            }
        } else if (correctCount != 1) {
            throw new IllegalStateException(seed.type() + " requires exactly 1 correct answer in " + where);
        }
    }

    private void validateQuiz(SeedQuiz seed) {
        String where = "quiz preset " + seed.slug();
        requireText(seed.title(), "title in " + where);
        requireText(seed.slug(), "slug in " + where);
        requireText(seed.description(), "description in " + where);
        if (seed.questionCount() == null || seed.questionCount() < 1 || seed.questionCount() > 100) {
            throw new IllegalStateException("questionCount must be between 1 and 100 in " + where);
        }
        if (Boolean.TRUE.equals(seed.timed())
                && (seed.timeLimitSeconds() == null || seed.timeLimitSeconds() < 30 || seed.timeLimitSeconds() > 10_800)) {
            throw new IllegalStateException("Timed quiz needs timeLimitSeconds between 30 and 10800 in " + where);
        }
    }

    private String normalizeCode(String code) {
        return code == null || code.isBlank() ? null : code.stripTrailing();
    }

    private void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required field: " + field);
        }
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "<missing statement>";
        }
        return text.length() <= 60 ? text : text.substring(0, 57) + "...";
    }
}
