package com.springmaster.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.topic.CategorySummary;
import com.springmaster.dto.topic.TopicDetailResponse;
import com.springmaster.dto.topic.TopicDiagramResponse;
import com.springmaster.dto.topic.TopicSummaryResponse;
import com.springmaster.enums.Difficulty;
import com.springmaster.exception.InvalidRequestException;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.service.TopicService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TopicController.class)
@AutoConfigureMockMvc(addFilters = false)
class TopicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TopicService topicService;

    @Test
    void listBindsFiltersPaginationAndSorting() throws Exception {
        PageResponse<TopicSummaryResponse> page = new PageResponse<>(
                List.of(new TopicSummaryResponse(
                        1L, "Spring Security Filter Chain", "spring-security-filter-chain",
                        5L, "Spring Security", "spring-security", "shield", "#6366f1",
                        Difficulty.MEDIUM, 12, "Short explanation", 2, 2)),
                0, 12, 1, 1, true, true);
        when(topicService.list(eq("spring-security"), eq(Difficulty.MEDIUM), eq("filter"), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/topics")
                        .param("category", "spring-security")
                        .param("difficulty", "MEDIUM")
                        .param("search", "filter")
                        .param("page", "0")
                        .param("size", "12")
                        .param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].slug").value("spring-security-filter-chain"))
                .andExpect(jsonPath("$.content[0].difficulty").value("MEDIUM"))
                .andExpect(jsonPath("$.content[0].diagramCount").value(2))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(topicService).list(eq("spring-security"), eq(Difficulty.MEDIUM), eq("filter"), captor.capture());
        Pageable used = captor.getValue();
        assertThat(used.getPageNumber()).isZero();
        assertThat(used.getPageSize()).isEqualTo(12);
        assertThat(used.getSort().getOrderFor("title").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void listRejectsInvalidDifficultyWithBadRequestBody() throws Exception {
        mockMvc.perform(get("/api/v1/topics").param("difficulty", "IMPOSSIBLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("Invalid value 'IMPOSSIBLE' for parameter 'difficulty'")))
                .andExpect(jsonPath("$.path").value("/api/v1/topics"));
    }

    @Test
    void listReturnsBadRequestForUnsupportedSort() throws Exception {
        when(topicService.list(any(), any(), any(), any()))
                .thenThrow(new InvalidRequestException("Unsupported sort property: password"));

        mockMvc.perform(get("/api/v1/topics").param("sort", "password,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported sort property: password"));
    }

    @Test
    void getBySlugReturnsRevisionSheetWithDiagrams() throws Exception {
        TopicDetailResponse detail = new TopicDetailResponse(
                1L, "Spring Security Filter Chain", "spring-security-filter-chain",
                new CategorySummary(5L, "Spring Security", "spring-security", "shield", "#6366f1"),
                "Every request passes through the chain.",
                List.of("DelegatingFilterProxy", "FilterChainProxy"),
                List.of("@EnableWebSecurity"),
                "@Bean SecurityFilterChain chain(HttpSecurity http) { return http.build(); }",
                List.of("Disabling CSRF for browser apps"),
                Difficulty.MEDIUM, 12,
                List.of(new TopicDiagramResponse(9L, "Filter chain", "Request flow", "flowchart",
                        "flowchart LR\n A-->B", 1)),
                Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-02T10:00:00Z"));
        when(topicService.getBySlug("spring-security-filter-chain")).thenReturn(detail);

        mockMvc.perform(get("/api/v1/topics/spring-security-filter-chain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring Security Filter Chain"))
                .andExpect(jsonPath("$.category.slug").value("spring-security"))
                .andExpect(jsonPath("$.keyConcepts[1]").value("FilterChainProxy"))
                .andExpect(jsonPath("$.diagrams[0].title").value("Filter chain"))
                .andExpect(jsonPath("$.diagrams[0].mermaidCode").value("flowchart LR\n A-->B"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T10:00:00Z"));
    }

    @Test
    void getBySlugReturnsNotFoundErrorBody() throws Exception {
        when(topicService.getBySlug("nope")).thenThrow(new ResourceNotFoundException("Topic", "nope"));

        mockMvc.perform(get("/api/v1/topics/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Topic not found: nope"))
                .andExpect(jsonPath("$.path").value("/api/v1/topics/nope"));
    }
}
