package com.springmaster.dto.topic;

public record CategorySummary(
        Long id,
        String name,
        String slug,
        String icon,
        String color) {
}
