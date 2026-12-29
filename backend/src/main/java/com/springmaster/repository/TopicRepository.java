package com.springmaster.repository;

import com.springmaster.entity.Topic;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;

public interface TopicRepository extends JpaRepository<Topic, Long>, JpaSpecificationExecutor<Topic> {

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Topic> findAll(Specification<Topic> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "diagrams"})
    Optional<Topic> findBySlug(String slug);

    @EntityGraph(attributePaths = "category")
    Optional<Topic> findWithCategoryById(Long id);

    boolean existsBySlug(String slug);

    long countByCategoryId(Long categoryId);

    @Query("select t.category.id as categoryId, count(t) as total from Topic t group by t.category.id")
    List<CategoryCount> countByCategory();

    interface CategoryCount {
        Long getCategoryId();

        long getTotal();
    }
}
