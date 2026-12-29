package com.springmaster.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.enums.Difficulty;
import com.springmaster.support.MySqlTestSupport;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MySqlTestSupport.class)
class TopicRepositoryTest {

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private TopicDiagramRepository topicDiagramRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private EntityManager entityManager;

    private Category security;
    private Category jpa;
    private Topic filterChainTopic;
    private Topic nPlusOneTopic;

    @BeforeEach
    void setUp() {
        security = categoryRepository.save(Category.builder()
                .name("Spring Security")
                .slug("spring-security")
                .description("Authentication and authorization")
                .icon("shield")
                .color("#6366f1")
                .displayOrder(5)
                .build());
        jpa = categoryRepository.save(Category.builder()
                .name("Spring Data JPA")
                .slug("spring-data-jpa")
                .description("Repositories and mappings")
                .icon("database")
                .color("#0ea5e9")
                .displayOrder(3)
                .build());

        filterChainTopic = Topic.builder()
                .category(security)
                .title("Spring Security Filter Chain")
                .slug("spring-security-filter-chain")
                .shortExplanation("Every HTTP request passes through a chain of security filters before reaching a controller.")
                .keyConcepts(List.of("DelegatingFilterProxy", "FilterChainProxy", "SecurityFilterChain"))
                .importantAnnotations(List.of("@EnableWebSecurity", "@Bean SecurityFilterChain"))
                .codeExample("@Bean SecurityFilterChain chain(HttpSecurity http) { return http.build(); }")
                .commonMistakes(List.of("Disabling CSRF globally for a browser form app"))
                .difficulty(Difficulty.MEDIUM)
                .estimatedMinutes(12)
                .displayOrder(2)
                .build();
        filterChainTopic.addDiagram(TopicDiagram.builder()
                .title("Security filter chain")
                .description("Request flow through filters")
                .diagramType("flowchart")
                .mermaidCode("flowchart LR\n  A[Request] --> B[FilterChainProxy]")
                .displayOrder(1)
                .build());
        filterChainTopic.addDiagram(TopicDiagram.builder()
                .title("DelegatingFilterProxy")
                .description("Servlet container to Spring bridge")
                .diagramType("sequence")
                .mermaidCode("sequenceDiagram\n  Browser->>FilterChainProxy: request")
                .displayOrder(2)
                .build());

        nPlusOneTopic = Topic.builder()
                .category(jpa)
                .title("The N+1 Select Problem")
                .slug("n-plus-one-select-problem")
                .shortExplanation("Lazy loading a collection per parent triggers one extra query for each row.")
                .keyConcepts(List.of("Lazy loading", "JOIN FETCH", "@BatchSize"))
                .importantAnnotations(List.of("@EntityGraph", "@BatchSize"))
                .codeExample("List<Order> orders = orderRepository.findAll();")
                .commonMistakes(List.of("Ignoring SQL logs in tests"))
                .difficulty(Difficulty.HARD)
                .estimatedMinutes(15)
                .displayOrder(1)
                .build();

        topicRepository.saveAll(List.of(filterChainTopic, nPlusOneTopic));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void findBySlugLoadsCategoryDiagramJsonListsAndOrderedDiagrams() {
        Topic topic = topicRepository.findBySlug("spring-security-filter-chain").orElseThrow();

        assertThat(topic.getCategory().getName()).isEqualTo("Spring Security");
        assertThat(topic.getDifficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(topic.getKeyConcepts()).containsExactly("DelegatingFilterProxy", "FilterChainProxy", "SecurityFilterChain");
        assertThat(topic.getImportantAnnotations()).hasSize(2);
        assertThat(topic.getCommonMistakes()).hasSize(1);
        assertThat(topic.getDiagrams())
                .extracting(TopicDiagram::getTitle)
                .containsExactly("Security filter chain", "DelegatingFilterProxy");
        assertThat(topic.getCreatedAt()).isNotNull();
    }

    @Test
    void specificationFiltersByCategoryDifficultyAndSearch() {
        Specification<Topic> securityOnly = TopicSpecifications.filtered("spring-security", null, null);
        Page<Topic> byCategory = topicRepository.findAll(securityOnly, PageRequest.of(0, 10));
        assertThat(byCategory.getTotalElements()).isEqualTo(1);
        assertThat(byCategory.getContent().get(0).getCategory().getSlug()).isEqualTo("spring-security");

        Page<Topic> hardOnly = topicRepository.findAll(
                TopicSpecifications.filtered(null, Difficulty.HARD, null), PageRequest.of(0, 10));
        assertThat(hardOnly.getContent()).extracting(Topic::getSlug).containsExactly("n-plus-one-select-problem");

        Page<Topic> searchTitle = topicRepository.findAll(
                TopicSpecifications.filtered(null, null, "FILTER chain"), PageRequest.of(0, 10));
        assertThat(searchTitle.getContent()).extracting(Topic::getSlug).containsExactly("spring-security-filter-chain");

        Page<Topic> searchExplanation = topicRepository.findAll(
                TopicSpecifications.filtered(null, null, "extra query"), PageRequest.of(0, 10));
        assertThat(searchExplanation.getContent()).extracting(Topic::getSlug).containsExactly("n-plus-one-select-problem");

        Page<Topic> noMatch = topicRepository.findAll(
                TopicSpecifications.filtered("spring-data-jpa", Difficulty.EASY, "lazy"), PageRequest.of(0, 10));
        assertThat(noMatch.getTotalElements()).isZero();
    }

    @Test
    void specificationSupportsPagingAndSorting() {
        Page<Topic> firstPage = topicRepository.findAll(
                TopicSpecifications.filtered(null, null, null),
                PageRequest.of(0, 1, Sort.by(Sort.Order.asc("displayOrder"), Sort.Order.asc("title"))));

        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(Topic::getSlug).containsExactly("n-plus-one-select-problem");
    }

    @Test
    void countsTopicsPerCategoryAndDiagramsPerTopic() {
        Map<Long, Long> perCategory = topicRepository.countByCategory().stream()
                .collect(Collectors.toMap(TopicRepository.CategoryCount::getCategoryId, TopicRepository.CategoryCount::getTotal));
        assertThat(perCategory).containsEntry(security.getId(), 1L).containsEntry(jpa.getId(), 1L);
        assertThat(topicRepository.countByCategoryId(security.getId())).isEqualTo(1L);

        Map<Long, Long> diagramsPerTopic = topicDiagramRepository
                .countByTopicIds(List.of(filterChainTopic.getId(), nPlusOneTopic.getId())).stream()
                .collect(Collectors.toMap(TopicDiagramRepository.TopicCount::getTopicId, TopicDiagramRepository.TopicCount::getTotal));
        assertThat(diagramsPerTopic).containsEntry(filterChainTopic.getId(), 2L);
        assertThat(diagramsPerTopic).doesNotContainKey(nPlusOneTopic.getId());
    }

    @Test
    void catalogQueryOrdersByCategoryThenTopicThenDiagram() {
        Category first = categoryRepository.save(Category.builder()
                .name("Spring Boot Fundamentals").slug("spring-boot-fundamentals").displayOrder(1).build());
        Topic basics = Topic.builder()
                .category(first).title("Spring IoC Container").slug("spring-ioc-container")
                .shortExplanation("Container manages beans.").keyConcepts(List.of("BeanFactory"))
                .importantAnnotations(List.of("@Component")).codeExample("@Component class A {}")
                .commonMistakes(List.of("Calling new on managed beans"))
                .difficulty(Difficulty.EASY).estimatedMinutes(8).displayOrder(1).build();
        basics.addDiagram(TopicDiagram.builder().title("IoC").diagramType("flowchart")
                .mermaidCode("flowchart LR\n A-->B").displayOrder(1).build());
        topicRepository.save(basics);
        entityManager.flush();
        entityManager.clear();

        List<TopicDiagram> catalog = topicDiagramRepository.findAllForCatalog();

        // Only topics that own diagrams appear (the JPA topic has none).
        assertThat(catalog).extracting(d -> d.getTopic().getCategory().getSlug())
                .containsExactly("spring-boot-fundamentals", "spring-security", "spring-security");
        assertThat(catalog.get(0).getTopic().getTitle()).isEqualTo("Spring IoC Container");
        assertThat(catalog.subList(1, 3)).extracting(TopicDiagram::getTitle)
                .containsExactly("Security filter chain", "DelegatingFilterProxy");
    }
}
