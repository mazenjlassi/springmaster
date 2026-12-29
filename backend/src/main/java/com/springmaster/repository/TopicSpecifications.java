package com.springmaster.repository;

import com.springmaster.entity.Topic;
import com.springmaster.enums.Difficulty;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class TopicSpecifications {

    private TopicSpecifications() {
    }

    public static Specification<Topic> filtered(String categorySlug, Difficulty difficulty, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (categorySlug != null && !categorySlug.isBlank()) {
                predicates.add(cb.equal(root.get("category").get("slug"), categorySlug.trim()));
            }
            if (difficulty != null) {
                predicates.add(cb.equal(root.get("difficulty"), difficulty));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("shortExplanation")), pattern)));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
