package com.springmaster.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedDiagram(
        String title,
        String description,
        String diagramType,
        int displayOrder,
        String mermaidCode) {
}
