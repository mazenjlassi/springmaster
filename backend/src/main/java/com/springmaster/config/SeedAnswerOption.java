package com.springmaster.config;

public record SeedAnswerOption(
        String key,
        String text,
        Boolean correct,
        String explanation) {
}
