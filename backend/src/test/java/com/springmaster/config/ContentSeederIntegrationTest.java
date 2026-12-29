package com.springmaster.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.enums.Difficulty;
import com.springmaster.repository.CategoryRepository;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies the YAML content packs load through the real MySQL schema and that the seeder is idempotent.
 * Cleans seeded rows afterwards so repository slice tests always start from an empty database.
 */
@SpringBootTest(properties = "app.seed.enabled=true")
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

        contentSeeder.run(null);

        assertThat(categoryRepository.count()).isEqualTo(categoriesBefore);
        assertThat(topicRepository.count()).isEqualTo(topicsBefore);
        assertThat(topicDiagramRepository.count()).isEqualTo(diagramsBefore);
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
        jdbcTemplate.update("DELETE FROM topic_diagrams");
        jdbcTemplate.update("DELETE FROM topics");
        jdbcTemplate.update("DELETE FROM categories");
    }
}
