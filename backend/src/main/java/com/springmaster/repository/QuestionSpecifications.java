package com.springmaster.repository;

import com.springmaster.entity.Question;
import com.springmaster.enums.Difficulty;
import com.springmaster.enums.QuestionType;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class QuestionSpecifications {

    private QuestionSpecifications() {
    }

    public static Specification<Question> matching(
            Collection<Long> categoryIds, Difficulty difficulty, Collection<QuestionType> questionTypes) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (difficulty != null) {
                predicates.add(cb.equal(root.get("difficulty"), difficulty));
            }
            if (categoryIds != null && !categoryIds.isEmpty()) {
                Join<Object, Object> topic = root.join("topic");
                predicates.add(topic.get("category").get("id").in(categoryIds));
            }
            if (questionTypes != null && !questionTypes.isEmpty()) {
                predicates.add(root.get("type").in(questionTypes));
            } else {
                predicates.add(cb.notEqual(root.get("type"), QuestionType.INTERVIEW));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
