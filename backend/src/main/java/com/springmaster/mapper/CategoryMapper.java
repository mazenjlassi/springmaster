package com.springmaster.mapper;

import com.springmaster.dto.category.CategoryResponse;
import com.springmaster.entity.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category, long topicCount) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getIcon(),
                category.getColor(),
                category.getDisplayOrder(),
                topicCount);
    }
}
