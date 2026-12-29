package com.springmaster.repository;

import com.springmaster.entity.TopicDiagram;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TopicDiagramRepository extends JpaRepository<TopicDiagram, Long> {

    @Query("""
            select d from TopicDiagram d
            join fetch d.topic t
            join fetch t.category c
            order by c.displayOrder asc, t.displayOrder asc, d.displayOrder asc, d.id asc
            """)
    List<TopicDiagram> findAllForCatalog();

    @Query("""
            select d.topic.id as topicId, count(d) as total
            from TopicDiagram d
            where d.topic.id in :topicIds
            group by d.topic.id
            """)
    List<TopicCount> countByTopicIds(@Param("topicIds") Collection<Long> topicIds);

    interface TopicCount {
        Long getTopicId();

        long getTotal();
    }
}
