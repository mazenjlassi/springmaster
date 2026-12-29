package com.springmaster.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.springmaster.dto.category.CategoryResponse;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.service.CategoryService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CategoryController.class)
@AutoConfigureMockMvc(addFilters = false)
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void listReturnsCategoriesWithTopicCounts() throws Exception {
        when(categoryService.getAll()).thenReturn(List.of(
                new CategoryResponse(1L, "Spring Boot Fundamentals", "spring-boot-fundamentals",
                        "Core container and auto-configuration", "rocket", "#22c55e", 1, 4),
                new CategoryResponse(5L, "Spring Security", "spring-security",
                        "Authentication and authorization", "shield", "#6366f1", 5, 6)));

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].slug").value("spring-boot-fundamentals"))
                .andExpect(jsonPath("$[0].topicCount").value(4))
                .andExpect(jsonPath("$[1].name").value("Spring Security"));
    }

    @Test
    void getBySlugReturnsCategory() throws Exception {
        when(categoryService.getBySlug("spring-security")).thenReturn(
                new CategoryResponse(5L, "Spring Security", "spring-security",
                        "Authentication and authorization", "shield", "#6366f1", 5, 6));

        mockMvc.perform(get("/api/v1/categories/spring-security"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.displayOrder").value(5));
    }

    @Test
    void getBySlugReturnsNotFound() throws Exception {
        when(categoryService.getBySlug("missing")).thenThrow(new ResourceNotFoundException("Category", "missing"));

        mockMvc.perform(get("/api/v1/categories/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Category not found: missing"));
    }
}
