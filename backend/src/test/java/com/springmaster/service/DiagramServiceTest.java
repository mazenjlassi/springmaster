package com.springmaster.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.springmaster.dto.diagram.DiagramCatalogItemResponse;
import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.enums.Difficulty;
import com.springmaster.mapper.DiagramMapper;
import com.springmaster.repository.TopicDiagramRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiagramServiceTest {

    @Mock
    private TopicDiagramRepository topicDiagramRepository;

    private DiagramService diagramService;

    @BeforeEach
    void setUp() {
        diagramService = new DiagramService(topicDiagramRepository, new DiagramMapper());
    }

    @Test
    void catalogMapsTopicAndCategoryMetadata() {
        Category category = Category.builder()
                .id(1L).name("Spring Security").slug("spring-security").displayOrder(5).build();
        Topic topic = Topic.builder()
                .id(2L).category(category).title("Security Filter Chain").slug("security-filter-chain")
                .shortExplanation("chain").keyConcepts(List.of()).importantAnnotations(List.of())
                .codeExample("code").commonMistakes(List.of()).difficulty(Difficulty.MEDIUM)
                .estimatedMinutes(10).displayOrder(1).build();
        TopicDiagram diagram = TopicDiagram.builder()
                .id(3L).topic(topic).title("Filter chain").description("Request flow")
                .diagramType("flowchart").mermaidCode("flowchart LR\n A-->B").displayOrder(2).build();
        when(topicDiagramRepository.findAllForCatalog()).thenReturn(List.of(diagram));

        List<DiagramCatalogItemResponse> catalog = diagramService.getCatalog();

        assertThat(catalog).hasSize(1);
        DiagramCatalogItemResponse item = catalog.get(0);
        assertThat(item.id()).isEqualTo(3L);
        assertThat(item.topicId()).isEqualTo(2L);
        assertThat(item.topicTitle()).isEqualTo("Security Filter Chain");
        assertThat(item.topicSlug()).isEqualTo("security-filter-chain");
        assertThat(item.categoryName()).isEqualTo("Spring Security");
        assertThat(item.categorySlug()).isEqualTo("spring-security");
        assertThat(item.title()).isEqualTo("Filter chain");
        assertThat(item.description()).isEqualTo("Request flow");
        assertThat(item.diagramType()).isEqualTo("flowchart");
        assertThat(item.mermaidCode()).isEqualTo("flowchart LR\n A-->B");
        assertThat(item.displayOrder()).isEqualTo(2);
    }

    @Test
    void catalogIsEmptyWhenNoDiagramsExist() {
        when(topicDiagramRepository.findAllForCatalog()).thenReturn(List.of());

        assertThat(diagramService.getCatalog()).isEmpty();
    }
}
