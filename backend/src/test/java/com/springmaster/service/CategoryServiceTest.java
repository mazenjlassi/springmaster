package com.springmaster.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.springmaster.dto.category.CategoryResponse;
import com.springmaster.entity.Category;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.CategoryMapper;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.TopicRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private TopicRepository topicRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository, topicRepository, new CategoryMapper());
    }

    @Test
    void getAllReturnsCategoriesWithTopicCountsAndZeroForEmpty() {
        Category security = category(1L, "Spring Security", "spring-security", 5);
        Category jpa = category(2L, "Spring Data JPA", "spring-data-jpa", 3);
        when(categoryRepository.findAllByOrderByDisplayOrderAscNameAsc()).thenReturn(List.of(jpa, security));
        when(topicRepository.countByCategory()).thenReturn(List.of(categoryCount(1L, 7L)));

        List<CategoryResponse> result = categoryService.getAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).slug()).isEqualTo("spring-data-jpa");
        assertThat(result.get(0).topicCount()).isZero();
        assertThat(result.get(1).slug()).isEqualTo("spring-security");
        assertThat(result.get(1).topicCount()).isEqualTo(7L);
        assertThat(result.get(1).name()).isEqualTo("Spring Security");
        assertThat(result.get(1).icon()).isEqualTo("shield");
        assertThat(result.get(1).color()).isEqualTo("#6366f1");
    }

    @Test
    void getBySlugReturnsCategoryWithCount() {
        Category security = category(1L, "Spring Security", "spring-security", 5);
        when(categoryRepository.findBySlug("spring-security")).thenReturn(Optional.of(security));
        when(topicRepository.countByCategoryId(1L)).thenReturn(6L);

        CategoryResponse response = categoryService.getBySlug("spring-security");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.slug()).isEqualTo("spring-security");
        assertThat(response.topicCount()).isEqualTo(6L);
        verify(topicRepository).countByCategoryId(1L);
    }

    @Test
    void getBySlugThrowsWhenMissing() {
        when(categoryRepository.findBySlug("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.getBySlug("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Category not found: missing");
        verifyNoInteractions(topicRepository);
    }

    private static Category category(Long id, String name, String slug, int order) {
        return Category.builder()
                .id(id).name(name).slug(slug).description("About " + name)
                .icon("shield").color("#6366f1").displayOrder(order).build();
    }

    private static TopicRepository.CategoryCount categoryCount(Long categoryId, long total) {
        return new TopicRepository.CategoryCount() {
            @Override
            public Long getCategoryId() {
                return categoryId;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }
}
