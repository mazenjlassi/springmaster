package com.springmaster.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.springmaster.entity.Category;
import com.springmaster.entity.Topic;
import com.springmaster.entity.TopicDiagram;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.TopicRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent content seeder. Reads categories and topics (with Mermaid diagrams) from YAML resources.
 * Existing rows (matched by slug) are never overwritten, so admin edits survive restarts.
 */
@Slf4j
@Component
@Order(10)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class ContentSeeder implements ApplicationRunner {

    private static final String CATEGORIES_LOCATION = "seed/categories.yml";
    private static final String TOPICS_PATTERN = "classpath*:seed/topics/*.yml";

    private final CategoryRepository categoryRepository;
    private final TopicRepository topicRepository;
    private final ResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final YAMLMapper yamlMapper = YAMLMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public ContentSeeder(CategoryRepository categoryRepository, TopicRepository topicRepository) {
        this.categoryRepository = categoryRepository;
        this.topicRepository = topicRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        int categoriesCreated = seedCategories();
        int topicsCreated = seedTopics();
        if (categoriesCreated > 0 || topicsCreated > 0) {
            log.info("Content seed complete: {} categories and {} topics created", categoriesCreated, topicsCreated);
        }
    }

    private int seedCategories() throws IOException {
        SeedCategory[] seeds;
        try (InputStream in = resourceResolver.getResource("classpath:" + CATEGORIES_LOCATION).getInputStream()) {
            seeds = yamlMapper.readValue(in, SeedCategory[].class);
        }

        int created = 0;
        for (SeedCategory seed : seeds) {
            requireText(seed.name(), "category name");
            requireText(seed.slug(), "category slug");
            if (categoryRepository.existsBySlug(seed.slug())) {
                continue;
            }
            categoryRepository.save(Category.builder()
                    .name(seed.name())
                    .slug(seed.slug())
                    .description(seed.description())
                    .icon(seed.icon())
                    .color(seed.color())
                    .displayOrder(seed.displayOrder())
                    .build());
            created++;
        }
        return created;
    }

    private int seedTopics() throws IOException {
        Resource[] resources = resourceResolver.getResources(TOPICS_PATTERN);
        Arrays.sort(resources, Comparator.comparing(Resource::getFilename));

        int created = 0;
        for (Resource resource : resources) {
            String filename = resource.getFilename();
            if (filename == null || !filename.endsWith(".yml")) {
                continue;
            }
            String categorySlug = filename.substring(0, filename.length() - ".yml".length());
            Category category = categoryRepository.findBySlug(categorySlug)
                    .orElseThrow(() -> new IllegalStateException(
                            "Topic seed file " + filename + " references unknown category slug: " + categorySlug));

            SeedTopic[] topics;
            try (InputStream in = resource.getInputStream()) {
                topics = yamlMapper.readValue(in, SeedTopic[].class);
            }

            for (SeedTopic seed : topics) {
                validateTopic(seed, filename);
                if (topicRepository.existsBySlug(seed.slug())) {
                    continue;
                }
                Topic topic = Topic.builder()
                        .category(category)
                        .title(seed.title())
                        .slug(seed.slug())
                        .shortExplanation(seed.shortExplanation())
                        .keyConcepts(seed.keyConcepts())
                        .importantAnnotations(seed.importantAnnotations())
                        .codeExample(seed.codeExample())
                        .commonMistakes(seed.commonMistakes())
                        .difficulty(seed.difficulty())
                        .estimatedMinutes(seed.estimatedMinutes())
                        .displayOrder(seed.displayOrder())
                        .build();

                for (SeedDiagram diagramSeed : seed.diagrams()) {
                    topic.addDiagram(TopicDiagram.builder()
                            .title(diagramSeed.title())
                            .description(diagramSeed.description())
                            .diagramType(diagramSeed.diagramType())
                            .mermaidCode(diagramSeed.mermaidCode())
                            .displayOrder(diagramSeed.displayOrder())
                            .build());
                }
                topicRepository.save(topic);
                created++;
            }
        }
        return created;
    }

    private void validateTopic(SeedTopic seed, String filename) {
        String where = filename + ":" + seed.slug();
        requireText(seed.title(), "title in " + where);
        requireText(seed.slug(), "slug in " + where);
        requireText(seed.shortExplanation(), "shortExplanation in " + where);
        requireText(seed.codeExample(), "codeExample in " + where);
        if (seed.difficulty() == null) {
            throw new IllegalStateException("Missing difficulty in " + where);
        }
        if (seed.estimatedMinutes() <= 0) {
            throw new IllegalStateException("estimatedMinutes must be positive in " + where);
        }
        requireList(seed.keyConcepts(), "keyConcepts", where);
        requireList(seed.importantAnnotations(), "importantAnnotations", where);
        requireList(seed.commonMistakes(), "commonMistakes", where);
        if (seed.diagrams() == null || seed.diagrams().isEmpty()) {
            throw new IllegalStateException("At least one diagram is required in " + where);
        }
        for (SeedDiagram diagram : seed.diagrams()) {
            requireText(diagram.title(), "diagram title in " + where);
            requireText(diagram.diagramType(), "diagram type in " + where);
            requireText(diagram.mermaidCode(), "diagram mermaidCode in " + where);
        }
    }

    private void requireList(java.util.List<String> values, String field, String where) {
        if (values == null || values.isEmpty() || values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalStateException("Field '" + field + "' must be a non-empty list without blanks in " + where);
        }
    }

    private void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required seed field: " + field);
        }
    }
}
