package com.springmaster.controller;

import com.springmaster.dto.diagram.DiagramCatalogItemResponse;
import com.springmaster.service.DiagramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/diagrams")
@Tag(name = "Diagrams", description = "Catalog of Mermaid diagrams attached to revision topics")
public class DiagramController {

    private final DiagramService diagramService;

    public DiagramController(DiagramService diagramService) {
        this.diagramService = diagramService;
    }

    @GetMapping
    @Operation(summary = "List every diagram in category/topic display order")
    public List<DiagramCatalogItemResponse> list() {
        return diagramService.getCatalog();
    }
}
