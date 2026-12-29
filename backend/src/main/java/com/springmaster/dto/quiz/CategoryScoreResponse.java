package com.springmaster.dto.quiz;

import java.math.BigDecimal;

public record CategoryScoreResponse(
        Long categoryId,
        String name,
        String slug,
        int total,
        int correct,
        BigDecimal scorePercent) {
}
