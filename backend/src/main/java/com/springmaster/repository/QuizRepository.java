package com.springmaster.repository;

import com.springmaster.entity.Quiz;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    @EntityGraph(attributePaths = {"category", "topics"})
    List<Quiz> findByActiveTrueOrderByIdAsc();

    @EntityGraph(attributePaths = {"category", "topics"})
    Optional<Quiz> findBySlug(String slug);

    @EntityGraph(attributePaths = {"category", "topics"})
    Optional<Quiz> findDetailedById(Long id);

    boolean existsBySlug(String slug);
}
