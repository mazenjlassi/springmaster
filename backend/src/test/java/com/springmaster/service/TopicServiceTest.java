package com.springmaster.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.topic.TopicDetailResponse;
import com.springmaster.dto.topic.TopicSummaryResponse;
import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.enums.Difficulty;
import com.springmaster.exception.InvalidRequestException;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.TopicMapper;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.TopicDiagramRepository;
import com.springmaster.repository.TopicRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class TopicServiceTest {

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private TopicDiagramRepository topicDiagramRepository;

    private TopicService topicService;

    @BeforeEach
    void setUp() {
        topicService = new TopicService(topicRepository, categoryRepository, topicDiagramRepository, new TopicMapper());
    }

    @Test
    void listAppliesDefaultSortAndMapsDiagramCounts() {
        Category security = category(1L, "Spring Security", "spring-security");
        Topic first = topic(10L, security, "Security Filter Chain", "security-filter-chain", Difficulty.MEDIUM);
        Topic second = topic(11L, security, "Method Security", "method-security", Difficulty.EASY);

        when(topicRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 12), 2));
        when(topicDiagramRepository.countByTopicIds(anyCollection()))
                .thenReturn(List.of(diagramCount(10L, 2L)));

        PageResponse<TopicSummaryResponse> result = topicService.list(null, null, "   ", PageRequest.of(0, 12));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(topicRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort().toList())
                .extracting(Sort.Order::getProperty)
                .containsExactly("displayOrder", "title");
        assertThat(pageableCaptor.getValue().getSort().toList())
                .extracting(Sort.Order::getDirection)
                .containsOnly(Sort.Direction.ASC);

        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(12);
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.totalPages()).isEqualTo(1);
        assertThat(result.first()).isTrue();
        assertThat(result.last()).isTrue();
        assertThat(result.content()).hasSize(2);

        TopicSummaryResponse firstSummary = result.content().get(0);
        assertThat(firstSummary.id()).isEqualTo(10L);
        assertThat(firstSummary.slug()).isEqualTo("security-filter-chain");
        assertThat(firstSummary.categoryName()).isEqualTo("Spring Security");
        assertThat(firstSummary.categorySlug()).isEqualTo("spring-security");
        assertThat(firstSummary.diagramCount()).isEqualTo(2);
        assertThat(result.content().get(1).diagramCount()).isZero();
        verify(categoryRepository, never()).existsBySlug(any());
    }

    @Test
    void listKeepsExplicitSortAndValidatesKnownCategory() {
        when(categoryRepository.existsBySlug("spring-security")).thenReturn(true);
        when(topicRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 5), 0));

        Pageable request = PageRequest.of(1, 5, Sort.by(Sort.Order.desc("title")));
        PageResponse<TopicSummaryResponse> result =
                topicService.list(" spring-security ", Difficulty.HARD, "jwt", request);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(topicRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("title").getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(5);
        assertThat(result.content()).isEmpty();
        verify(topicDiagramRepository, never()).countByTopicIds(anyCollection());
    }

    @Test
    void listRejectsUnknownCategory() {
        when(categoryRepository.existsBySlug("unknown")).thenReturn(false);

        assertThatThrownBy(() -> topicService.list("unknown", null, null, PageRequest.of(0, 12)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Category not found: unknown");
        verifyNoInteractions(topicRepository);
    }

    @Test
    void listRejectsUnsupportedSortProperty() {
        Pageable pageable = PageRequest.of(0, 12, Sort.by("password"));

        assertThatThrownBy(() -> topicService.list(null, null, null, pageable))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Unsupported sort property: password");
        verifyNoInteractions(topicRepository);
    }

    @Test
    void listRejectsPageSizeAboveLimit() {
        Pageable pageable = PageRequest.of(0, 51);

        assertThatThrownBy(() -> topicService.list(null, null, null, pageable))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Page size must be between 1 and 50");
        verifyNoInteractions(topicRepository);
    }

    @Test
    void getBySlugReturnsFullRevisionSheet() {
        Category category = category(2L, "Spring Security", "spring-security");
        Topic topic = topic(20L, category, "Security Filter Chain", "security-filter-chain", Difficulty.HARD);
        topic.setShortExplanation("Every request crosses the filter chain.");
        topic.setKeyConcepts(List.of("FilterChainProxy", "SecurityContextHolder"));
        topic.setImportantAnnotations(List.of("@EnableWebSecurity"));
        topic.setCodeExample("@Bean SecurityFilterChain chain(HttpSecurity http) { return http.build(); }");
        topic.setCommonMistakes(List.of("Disabling CSRF for browser apps"));
        topic.setEstimatedMinutes(14);
        topic.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        topic.setUpdatedAt(Instant.parse("2026-01-02T10:00:00Z"));
        topic.setDiagrams(new ArrayList<>(List.of(
                TopicDiagram.builder().id(100L).topic(topic).title("Filter chain").description("Filters")
                        .diagramType("flowchart").mermaidCode("flowchart LR\n A-->B").displayOrder(1).build(),
                TopicDiagram.builder().id(101L).topic(topic).title("JWT path").description("Token flow")
                        .diagramType("sequence").mermaidCode("sequenceDiagram\n A->>B: request").displayOrder(2).build())));

        when(topicRepository.findBySlug("security-filter-chain")).thenReturn(Optional.of(topic));

        TopicDetailResponse response = topicService.getBySlug("security-filter-chain");

        assertThat(response.id()).isEqualTo(20L);
        assertThat(response.title()).isEqualTo("Security Filter Chain");
        assertThat(response.category().slug()).isEqualTo("spring-security");
        assertThat(response.difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(response.estimatedMinutes()).isEqualTo(14);
        assertThat(response.shortExplanation()).isEqualTo("Every request crosses the filter chain.");
        assertThat(response.keyConcepts()).containsExactly("FilterChainProxy", "SecurityContextHolder");
        assertThat(response.importantAnnotations()).containsExactly("@EnableWebSecurity");
        assertThat(response.commonMistakes()).containsExactly("Disabling CSRF for browser apps");
        assertThat(response.codeExample()).startsWith("@Bean SecurityFilterChain");
        assertThat(response.diagrams()).extracting(d -> d.title()).containsExactly("Filter chain", "JWT path");
        assertThat(response.diagrams().get(0).mermaidCode()).isEqualTo("flowchart LR\n A-->B");
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
        verifyNoInteractions(topicDiagramRepository, categoryRepository);
    }

    @Test
    void getBySlugThrowsWhenMissing() {
        when(topicRepository.findBySlug("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> topicService.getBySlug("nope"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Topic not found: nope");
    }

    private static Category category(Long id, String name, String slug) {
        return Category.builder()
                .id(id).name(name).slug(slug).icon("shield").color("#6366f1").displayOrder(1).build();
    }

    private static Topic topic(Long id, Category category, String title, String slug, Difficulty difficulty) {
        return Topic.builder()
                .id(id).category(category).title(title).slug(slug)
                .shortExplanation("Short explanation for " + title)
                .keyConcepts(List.of("concept")).importantAnnotations(List.of("@Annotation"))
                .codeExample("code").commonMistakes(List.of("mistake"))
                .difficulty(difficulty).estimatedMinutes(10).displayOrder(1).build();
    }

    private static TopicDiagramRepository.TopicCount diagramCount(Long topicId, long total) {
        return new TopicDiagramRepository.TopicCount() {
            @Override
            public Long getTopicId() {
                return topicId;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }
}
