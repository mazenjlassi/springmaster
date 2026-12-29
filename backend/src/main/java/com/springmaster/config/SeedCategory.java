package com.springmaster.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedCategory(
        String name,
        String slug,
        String description,
        String icon,
        String color,
        int displayOrder) {
}
