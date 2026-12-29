package com.springmaster.service;

import com.springmaster.dto.diagram.DiagramCatalogItemResponse;
import com.springmaster.mapper.DiagramMapper;
import com.springmaster.repository.TopicDiagramRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DiagramService {

    private final TopicDiagramRepository topicDiagramRepository;
    private final DiagramMapper diagramMapper;

    public DiagramService(TopicDiagramRepository topicDiagramRepository, DiagramMapper diagramMapper) {
        this.topicDiagramRepository = topicDiagramRepository;
        this.diagramMapper = diagramMapper;
    }

    public List<DiagramCatalogItemResponse> getCatalog() {
        return topicDiagramRepository.findAllForCatalog().stream()
                .map(diagramMapper::toCatalogItem)
                .toList();
    }
}
