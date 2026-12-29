package com.springmaster.repository;

import com.springmaster.entity.QuizAttempt;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    @EntityGraph(attributePaths = {
            "quiz",
            "categories",
            "questionAttempts",
            "questionAttempts.question",
            "questionAttempts.question.topic",
            "questionAttempts.question.topic.category",
            "questionAttempts.selectedOptions"
    })
    Optional<QuizAttempt> findDetailedByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = "quiz")
    Page<QuizAttempt> findByUserId(Long userId, Pageable pageable);
}
