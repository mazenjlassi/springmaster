package com.springmaster.dto.topic;

public record TopicDiagramResponse(
        Long id,
        String title,
        String description,
        String diagramType,
        String mermaidCode,
        int displayOrder) {
}
