package com.springmaster.controller;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.topic.TopicDetailResponse;
import com.springmaster.dto.topic.TopicSummaryResponse;
import com.springmaster.enums.Difficulty;
import com.springmaster.service.TopicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/topics")
@Tag(name = "Topics", description = "Revision topics with summaries, annotations, code examples and diagrams")
public class TopicController {

    private final TopicService topicService;

    public TopicController(TopicService topicService) {
        this.topicService = topicService;
    }

    @GetMapping
    @Operation(summary = "List topics with optional category, difficulty and search filters plus pagination and sorting")
    public PageResponse<TopicSummaryResponse> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 12, sort = "displayOrder", direction = Sort.Direction.ASC) Pageable pageable) {
        return topicService.list(category, difficulty, search, pageable);
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get a full topic revision sheet by slug, including its diagrams")
    public TopicDetailResponse getBySlug(@PathVariable String slug) {
        return topicService.getBySlug(slug);
    }
}
