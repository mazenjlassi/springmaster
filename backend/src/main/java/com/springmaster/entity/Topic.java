package com.springmaster.entity;

import com.springmaster.enums.Difficulty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "topics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Topic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 160, unique = true)
    private String slug;

    @Column(name = "short_explanation", nullable = false, columnDefinition = "text")
    private String shortExplanation;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "key_concepts", nullable = false, columnDefinition = "json")
    private List<String> keyConcepts;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "important_annotations", nullable = false, columnDefinition = "json")
    private List<String> importantAnnotations;

    @Column(name = "code_example", nullable = false, columnDefinition = "longtext")
    private String codeExample;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "common_mistakes", nullable = false, columnDefinition = "json")
    private List<String> commonMistakes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @OneToMany(mappedBy = "topic", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC, id ASC")
    @Builder.Default
    private List<TopicDiagram> diagrams = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void addDiagram(TopicDiagram diagram) {
        diagrams.add(diagram);
        diagram.setTopic(this);
    }

    public void removeDiagram(TopicDiagram diagram) {
        diagrams.remove(diagram);
        diagram.setTopic(null);
    }
}
