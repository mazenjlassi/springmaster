package com.springmaster.dto.diagram;

public record DiagramCatalogItemResponse(
        Long id,
        Long topicId,
        String topicTitle,
        String topicSlug,
        String categoryName,
        String categorySlug,
        String title,
        String description,
        String diagramType,
        String mermaidCode,
        int displayOrder) {
}
