package com.springmaster.dto.category;

public record CategoryResponse(
        Long id,
        String name,
        String slug,
        String description,
        String icon,
        String color,
        int displayOrder,
        long topicCount) {
}
