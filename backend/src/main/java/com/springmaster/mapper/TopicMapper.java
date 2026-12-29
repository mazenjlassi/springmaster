package com.springmaster.mapper;

import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.dto.topic.TopicDetailResponse;
import com.springmaster.dto.topic.TopicDiagramResponse;
import com.springmaster.dto.topic.TopicSummaryResponse;
import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class TopicMapper {

    public TopicSummaryResponse toSummary(Topic topic, int diagramCount) {
        Category category = topic.getCategory();
        return new TopicSummaryResponse(
                topic.getId(),
                topic.getTitle(),
                topic.getSlug(),
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getIcon(),
                category.getColor(),
                topic.getDifficulty(),
                topic.getEstimatedMinutes(),
                topic.getShortExplanation(),
                diagramCount,
                topic.getDisplayOrder());
    }

    public TopicDetailResponse toDetail(Topic topic) {
        return new TopicDetailResponse(
                topic.getId(),
                topic.getTitle(),
                topic.getSlug(),
                toCategorySummary(topic.getCategory()),
                topic.getShortExplanation(),
                copy(topic.getKeyConcepts()),
                copy(topic.getImportantAnnotations()),
                topic.getCodeExample(),
                copy(topic.getCommonMistakes()),
                topic.getDifficulty(),
                topic.getEstimatedMinutes(),
                topic.getDiagrams().stream().map(this::toDiagram).toList(),
                topic.getCreatedAt(),
                topic.getUpdatedAt());
    }

    private CategorySummary toCategorySummary(Category category) {
        return new CategorySummary(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getIcon(),
                category.getColor());
    }

    private TopicDiagramResponse toDiagram(TopicDiagram diagram) {
        return new TopicDiagramResponse(
                diagram.getId(),
                diagram.getTitle(),
                diagram.getDescription(),
                diagram.getDiagramType(),
                diagram.getMermaidCode(),
                diagram.getDisplayOrder());
    }

    private List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
