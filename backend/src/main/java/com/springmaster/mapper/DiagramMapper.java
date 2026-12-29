package com.springmaster.mapper;

import com.springmaster.dto.diagram.DiagramCatalogItemResponse;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import org.springframework.stereotype.Component;

@Component
public class DiagramMapper {

    public DiagramCatalogItemResponse toCatalogItem(TopicDiagram diagram) {
        Topic topic = diagram.getTopic();
        return new DiagramCatalogItemResponse(
                diagram.getId(),
                topic.getId(),
                topic.getTitle(),
                topic.getSlug(),
                topic.getCategory().getName(),
                topic.getCategory().getSlug(),
                diagram.getTitle(),
                diagram.getDescription(),
                diagram.getDiagramType(),
                diagram.getMermaidCode(),
                diagram.getDisplayOrder());
    }
}
