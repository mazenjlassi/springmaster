package com.springmaster.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.springmaster.dto.diagram.DiagramCatalogItemResponse;
import com.springmaster.service.DiagramService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DiagramController.class)
@AutoConfigureMockMvc(addFilters = false)
class DiagramControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DiagramService diagramService;

    @Test
    void listReturnsDiagramCatalog() throws Exception {
        when(diagramService.getCatalog()).thenReturn(List.of(new DiagramCatalogItemResponse(
                9L, 4L, "Spring Security Filter Chain", "spring-security-filter-chain",
                "Spring Security", "spring-security", "Security filter chain",
                "Request flow through Spring Security filters", "flowchart",
                "flowchart LR\n A[Request] --> B[FilterChainProxy]", 1)));

        mockMvc.perform(get("/api/v1/diagrams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].topicSlug").value("spring-security-filter-chain"))
                .andExpect(jsonPath("$[0].categorySlug").value("spring-security"))
                .andExpect(jsonPath("$[0].diagramType").value("flowchart"))
                .andExpect(jsonPath("$[0].mermaidCode").value("flowchart LR\n A[Request] --> B[FilterChainProxy]"));
    }
}
