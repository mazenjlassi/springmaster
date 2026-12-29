package com.springmaster.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.springmaster.entity.AnswerOption;
import com.springmaster.entity.Category;
import com.springmaster.entity.Question;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.QuestionRepository;
import com.springmaster.repository.QuizRepository;
import com.springmaster.repository.TopicDiagramRepository;
import com.springmaster.repository.TopicRepository;
import com.springmaster.support.MySqlTestSupport;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Verifies the YAML content packs load through the real MySQL schema and that the seeder is idempotent.
 * Cleans seeded rows afterwards so repository slice tests always start from an empty database.
 */
@SpringBootTest(properties = "app.seed.enabled=true")
@AutoConfigureMockMvc
@Import(MySqlTestSupport.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class ContentSeederIntegrationTest {

    private static final Set<String> DIAGRAM_TYPES = Set.of("flowchart", "sequence", "state", "er");
    private static final Map<String, String> MERMAID_PREFIX_BY_TYPE = Map.of(
            "flowchart", "flowchart",
            "sequence", "sequenceDiagram",
            "state", "stateDiagram-v2",
            "er", "erDiagram");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContentSeeder contentSeeder;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private TopicDiagramRepository topicDiagramRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuizRepository quizRepository;

    @Autowired
    private QuizSeeder quizSeeder;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void seedsCategoriesTopicsAndDiagramsWithCompleteContent() {
        List<Category> categories = categoryRepository.findAll();
        assertThat(categories).hasSize(8);
        assertThat(categories).extracting(Category::getSlug).doesNotHaveDuplicates();
        assertThat(categories).allSatisfy(category -> {
            assertThat(category.getName()).isNotBlank();
            assertThat(category.getDescription()).isNotBlank();
            assertThat(category.getIcon()).isNotBlank();
            assertThat(category.getColor()).matches("#[0-9a-fA-F]{6}");
            assertThat(category.getDisplayOrder()).isPositive();
        });

        List<Topic> topics = topicRepository.findAll();
        assertThat(topics.size()).isGreaterThanOrEqualTo(40);
        assertThat(topics).extracting(Topic::getSlug).doesNotHaveDuplicates();
        assertThat(topics).extracting(Topic::getTitle).doesNotHaveDuplicates();
        assertThat(topics).extracting(t -> t.getCategory().getSlug()).containsOnly(
                "spring-boot-fundamentals", "spring-mvc-rest", "spring-data-jpa", "hibernate",
                "spring-security", "jwt-authentication", "testing", "advanced-spring-concepts");
        assertThat(topics).extracting(Topic::getDifficulty)
                .contains(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD);

        Map<String, Long> topicsPerCategory = topics.stream()
                .collect(Collectors.groupingBy(t -> t.getCategory().getSlug(), Collectors.counting()));
        assertThat(topicsPerCategory).hasSize(8);
        assertThat(topicsPerCategory.values()).allSatisfy(count -> assertThat(count).isGreaterThanOrEqualTo(5));

        assertThat(topics).allSatisfy(topic -> {
            assertThat(topic.getShortExplanation()).as(topic.getSlug()).hasSizeGreaterThan(80);
            assertThat(topic.getKeyConcepts()).as(topic.getSlug()).hasSizeGreaterThanOrEqualTo(3);
            assertThat(topic.getImportantAnnotations()).as(topic.getSlug()).isNotEmpty();
            assertThat(topic.getCommonMistakes()).as(topic.getSlug()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(topic.getCodeExample()).as(topic.getSlug()).isNotBlank();
            assertThat(topic.getEstimatedMinutes()).as(topic.getSlug()).isBetween(5, 30);
        });

        List<TopicDiagram> diagrams = topicDiagramRepository.findAll();
        Map<Long, Long> diagramsPerTopic = diagrams.stream()
                .collect(Collectors.groupingBy(d -> d.getTopic().getId(), Collectors.counting()));
        assertThat(topics).allSatisfy(topic -> assertThat(diagramsPerTopic)
                .as("diagrams of " + topic.getSlug())
                .containsKey(topic.getId()));

        assertThat(diagrams).allSatisfy(diagram -> {
            assertThat(DIAGRAM_TYPES).contains(diagram.getDiagramType());
            String code = diagram.getMermaidCode().trim();
            assertThat(code).as(diagram.getTopic().getSlug() + " / " + diagram.getTitle())
                    .startsWith(MERMAID_PREFIX_BY_TYPE.get(diagram.getDiagramType()));
            assertThat(diagram.getTitle()).isNotBlank();
            assertThat(diagram.getDescription()).isNotBlank();
            assertThat(diagram.getDisplayOrder()).isPositive();
        });
        assertThat(diagrams.size()).isGreaterThanOrEqualTo(50);

        // diagrams load ordered by displayOrder inside each topic
        assertThat(topics).allSatisfy(topic -> {
            assertThat(topic.getDiagrams()).as(topic.getSlug()).isNotEmpty();
            assertThat(topic.getDiagrams()).extracting(TopicDiagram::getDisplayOrder).isSorted();
        });
    }

    @Test
    void rerunningSeederIsIdempotent() throws Exception {
        long categoriesBefore = categoryRepository.count();
        long topicsBefore = topicRepository.count();
        long diagramsBefore = topicDiagramRepository.count();
        long questionsBefore = questionRepository.count();
        long quizzesBefore = quizRepository.count();

        contentSeeder.run(null);
        quizSeeder.run(null);

        assertThat(categoryRepository.count()).isEqualTo(categoriesBefore);
        assertThat(topicRepository.count()).isEqualTo(topicsBefore);
        assertThat(topicDiagramRepository.count()).isEqualTo(diagramsBefore);
        assertThat(questionRepository.count()).isEqualTo(questionsBefore);
        assertThat(quizRepository.count()).isEqualTo(quizzesBefore);
    }

    @Test
    void seedsQuestionBankMeetingCoverageTargets() {
        List<Question> questions = questionRepository.findAll();
        assertThat(questions.size()).isGreaterThanOrEqualTo(160);
        assertThat(questions).extracting(Question::getStatement).doesNotHaveDuplicates();

        Map<String, Long> byCategory = questions.stream()
                .collect(Collectors.groupingBy(q -> q.getTopic().getCategory().getSlug(), Collectors.counting()));
        assertThat(byCategory.get("spring-boot-fundamentals")).isGreaterThanOrEqualTo(30L);
        assertThat(byCategory.get("spring-mvc-rest")).isGreaterThanOrEqualTo(25L);
        long jpaAndHibernate = byCategory.getOrDefault("spring-data-jpa", 0L) + byCategory.getOrDefault("hibernate", 0L);
        assertThat(jpaAndHibernate).isGreaterThanOrEqualTo(30L);
        assertThat(byCategory.get("spring-security")).isGreaterThanOrEqualTo(40L);
        assertThat(byCategory.get("jwt-authentication")).isGreaterThanOrEqualTo(20L);
        assertThat(byCategory.get("testing")).isGreaterThanOrEqualTo(15L);

        assertThat(questions).extracting(Question::getType).contains(
                QuestionType.MULTIPLE_CHOICE,
                QuestionType.MULTIPLE_SELECT,
                QuestionType.TRUE_FALSE,
                QuestionType.CODE_OUTPUT,
                QuestionType.FIND_BUG,
                QuestionType.SCENARIO);
        assertThat(questions).extracting(Question::getDifficulty).contains(
                Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD);

        assertThat(questions).allSatisfy(question -> {
            assertThat(question.getStatement()).isNotBlank();
            assertThat(question.getExplanation()).as(question.getStatement()).hasSizeGreaterThan(30);
            assertThat(question.getTopic()).isNotNull();
            assertThat(question.getOptions()).as(question.getStatement()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(question.getOptions().stream().filter(AnswerOption::isCorrect).count())
                    .as(question.getStatement()).isGreaterThanOrEqualTo(1);
            assertThat(question.getOptions()).allSatisfy(option -> {
                assertThat(option.getOptionKey()).isNotBlank();
                assertThat(option.getText()).isNotBlank();
                assertThat(option.getExplanation()).as(question.getStatement()).isNotBlank();
            });
            if (question.getType() == QuestionType.CODE_OUTPUT || question.getType() == QuestionType.FIND_BUG) {
                assertThat(question.getCodeSnippet()).as(question.getStatement()).isNotBlank();
            }
        });

        List<Quiz> quizzes = quizRepository.findByActiveTrueOrderByIdAsc();
        assertThat(quizzes).hasSizeGreaterThanOrEqualTo(8);
        assertThat(quizzes).extracting(Quiz::getSlug).doesNotHaveDuplicates();
        assertThat(quizzes).allSatisfy(quiz -> {
            assertThat(quiz.getTitle()).isNotBlank();
            assertThat(quiz.getDescription()).isNotBlank();
            assertThat(quiz.isActive()).isTrue();
            if (quiz.isTimed()) {
                assertThat(quiz.getTimeLimitSeconds()).isPositive();
            }
        });
    }

    @Test
    void quizLifecycleGeneratesGradesAndReviewsAttemptThroughApi() throws Exception {
        String startBody = "{\"questionCount\":3,\"timed\":false}";
        String startJson = mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(startBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.questionCount").value(3))
                .andExpect(jsonPath("$.questions.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        JsonNode attempt = objectMapper.readTree(startJson);
        long attemptId = attempt.get("id").asLong();

        // In-progress questions must not leak correctness or explanations.
        JsonNode firstQuestion = attempt.get("questions").get(0);
        assertThat(firstQuestion.has("explanation")).isFalse();
        assertThat(firstQuestion.has("correct")).isFalse();
        assertThat(firstQuestion.has("correctOptionIds")).isFalse();
        JsonNode firstOption = firstQuestion.get("options").get(0);
        assertThat(firstOption.has("correct")).isFalse();
        assertThat(firstOption.has("explanation")).isFalse();

        // Submit with all questions left unanswered: score 0 with full explanations revealed.
        JsonNode submitted = objectMapper.readTree(mockMvc.perform(post("/api/v1/quiz-attempts/" + attemptId + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.correctCount").value(0))
                .andExpect(jsonPath("$.incorrectCount").value(3))
                .andReturn().getResponse().getContentAsString());
        assertThat(submitted.get("questions").get(0).get("explanation").asText()).isNotBlank();
        assertThat(submitted.get("questions").get(0).get("correctOptionIds").size()).isGreaterThanOrEqualTo(1);
        assertThat(submitted.get("categoryBreakdown").size()).isGreaterThanOrEqualTo(1);

        mockMvc.perform(get("/api/v1/quiz-attempts/" + attemptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.scorePercent").value(0.0));
        mockMvc.perform(get("/api/v1/quiz-attempts").param("page", "0").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(attemptId))
                .andExpect(jsonPath("$.content[0].status").value("SUBMITTED"));
        mockMvc.perform(post("/api/v1/quiz-attempts/" + attemptId + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void quizCatalogServesPresetsAndStartsTimedPresetAttempt() throws Exception {
        String listJson = mockMvc.perform(get("/api/v1/quizzes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9))
                .andReturn().getResponse().getContentAsString();
        JsonNode presets = objectMapper.readTree(listJson);
        long essentialsId = -1;
        for (JsonNode preset : presets) {
            if ("spring-boot-essentials".equals(preset.get("slug").asText())) {
                essentialsId = preset.get("id").asLong();
            }
        }
        assertThat(essentialsId).isPositive();

        mockMvc.perform(get("/api/v1/quizzes/spring-boot-essentials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring Boot Essentials"))
                .andExpect(jsonPath("$.questionCount").value(15))
                .andExpect(jsonPath("$.timed").value(true))
                .andExpect(jsonPath("$.timeLimitSeconds").value(900))
                .andExpect(jsonPath("$.category.slug").value("spring-boot-fundamentals"))
                .andExpect(jsonPath("$.topics.length()").value(5));

        mockMvc.perform(get("/api/v1/quizzes/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Quiz not found: does-not-exist"));

        JsonNode started = objectMapper.readTree(mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quizId\":" + essentialsId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quizSlug").value("spring-boot-essentials"))
                .andExpect(jsonPath("$.questionCount").value(15))
                .andExpect(jsonPath("$.questions.length()").value(15))
                .andExpect(jsonPath("$.timed").value(true))
                .andExpect(jsonPath("$.timeLimitSeconds").value(900))
                .andReturn().getResponse().getContentAsString());
        assertThat(started.get("expiresAt").asText()).isNotBlank();
        for (JsonNode question : started.get("questions")) {
            assertThat(question.get("category").get("slug").asText()).isEqualTo("spring-boot-fundamentals");
            assertThat(question.has("explanation")).isFalse();
        }

        mockMvc.perform(post("/api/v1/quizzes/attempts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionTypes\":[\"INTERVIEW\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "INTERVIEW questions belong to interview practice, not auto-graded quizzes"));
    }

    @Test
    void seededContentIsServedWithExpectedShape() {
        Topic topic = topicRepository.findBySlug("spring-security-filter-chain").orElseThrow();
        assertThat(topic.getCategory().getSlug()).isEqualTo("spring-security");
        assertThat(topic.getKeyConcepts()).isNotEmpty();
        assertThat(topic.getDiagrams()).hasSize(2)
                .extracting(TopicDiagram::getDiagramType)
                .containsExactly("flowchart", "sequence");

        Function<String, Long> diagramCountByCategory = slug -> jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM topic_diagrams d
                JOIN topics t ON t.id = d.topic_id
                JOIN categories c ON c.id = t.category_id
                WHERE c.slug = ?
                """,
                Long.class,
                slug);
        assertThat(diagramCountByCategory.apply("spring-security")).isGreaterThanOrEqualTo(10);
    }

    @AfterAll
    void cleanSeededContent() {
        jdbcTemplate.update("DELETE FROM question_attempt_selected_options");
        jdbcTemplate.update("DELETE FROM question_attempts");
        jdbcTemplate.update("DELETE FROM quiz_attempt_categories");
        jdbcTemplate.update("DELETE FROM quiz_attempts");
        jdbcTemplate.update("DELETE FROM answer_options");
        jdbcTemplate.update("DELETE FROM questions");
        jdbcTemplate.update("DELETE FROM quiz_topics");
        jdbcTemplate.update("DELETE FROM quizzes");
        jdbcTemplate.update("DELETE FROM topic_diagrams");
        jdbcTemplate.update("DELETE FROM topics");
        jdbcTemplate.update("DELETE FROM categories");
        jdbcTemplate.update("DELETE FROM user_roles");
        jdbcTemplate.update("DELETE FROM users");
        jdbcTemplate.update("DELETE FROM roles");
    }
}
