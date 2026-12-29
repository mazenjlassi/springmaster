package com.springmaster.service;

import com.springmaster.dto.common.PageResponse;
import com.springmaster.dto.topic.TopicDetailResponse;
import com.springmaster.dto.topic.TopicSummaryResponse;
import com.springmaster.entity.Topic;
import com.springmaster.enums.Difficulty;
import com.springmaster.exception.InvalidRequestException;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.TopicMapper;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.TopicDiagramRepository;
import com.springmaster.repository.TopicRepository;
import com.springmaster.repository.TopicSpecifications;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TopicService {

    static final Set<String> SORTABLE_PROPERTIES =
            Set.of("displayOrder", "title", "difficulty", "estimatedMinutes", "createdAt", "id");
    static final int MAX_PAGE_SIZE = 50;

    private final TopicRepository topicRepository;
    private final CategoryRepository categoryRepository;
    private final TopicDiagramRepository topicDiagramRepository;
    private final TopicMapper topicMapper;

    public TopicService(
            TopicRepository topicRepository,
            CategoryRepository categoryRepository,
            TopicDiagramRepository topicDiagramRepository,
            TopicMapper topicMapper) {
        this.topicRepository = topicRepository;
        this.categoryRepository = categoryRepository;
        this.topicDiagramRepository = topicDiagramRepository;
        this.topicMapper = topicMapper;
    }

    public PageResponse<TopicSummaryResponse> list(
            String categorySlug, Difficulty difficulty, String search, Pageable pageable) {
        String normalizedCategory = normalizeCategory(categorySlug);
        if (normalizedCategory != null && !categoryRepository.existsBySlug(normalizedCategory)) {
            throw new ResourceNotFoundException("Category", normalizedCategory);
        }

        Pageable safePageable = sanitize(pageable);
        Page<Topic> topics = topicRepository.findAll(
                TopicSpecifications.filtered(normalizedCategory, difficulty, search), safePageable);

        Map<Long, Long> diagramCounts = topics.isEmpty()
                ? Map.of()
                : topicDiagramRepository
                        .countByTopicIds(topics.getContent().stream().map(Topic::getId).toList())
                        .stream()
                        .collect(Collectors.toMap(
                                TopicDiagramRepository.TopicCount::getTopicId,
                                TopicDiagramRepository.TopicCount::getTotal));

        Page<TopicSummaryResponse> mapped = topics.map(topic ->
                topicMapper.toSummary(topic, diagramCounts.getOrDefault(topic.getId(), 0L).intValue()));
        return PageResponse.from(mapped);
    }

    public TopicDetailResponse getBySlug(String slug) {
        Topic topic = topicRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Topic", slug));
        return topicMapper.toDetail(topic);
    }

    private String normalizeCategory(String categorySlug) {
        return categorySlug == null || categorySlug.isBlank() ? null : categorySlug.trim();
    }

    private Pageable sanitize(Pageable pageable) {
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Order.asc("displayOrder"), Sort.Order.asc("title"));
        } else {
            List<Sort.Order> orders = sort.stream().toList();
            for (Sort.Order order : orders) {
                if (!SORTABLE_PROPERTIES.contains(order.getProperty())) {
                    throw new InvalidRequestException("Unsupported sort property: " + order.getProperty()
                            + ". Allowed: " + String.join(", ", SORTABLE_PROPERTIES.stream().sorted().toList()));
                }
            }
            sort = Sort.by(orders);
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
