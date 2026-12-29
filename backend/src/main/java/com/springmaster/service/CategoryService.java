package com.springmaster.service;

import com.springmaster.dto.category.CategoryResponse;
import com.springmaster.entity.Category;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.CategoryMapper;
import com.springmaster.repository.CategoryRepository;
import com.springmaster.repository.TopicRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TopicRepository topicRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(
            CategoryRepository categoryRepository,
            TopicRepository topicRepository,
            CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.topicRepository = topicRepository;
        this.categoryMapper = categoryMapper;
    }

    public List<CategoryResponse> getAll() {
        Map<Long, Long> topicCounts = topicRepository.countByCategory().stream()
                .collect(Collectors.toMap(TopicRepository.CategoryCount::getCategoryId, TopicRepository.CategoryCount::getTotal));

        return categoryRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(category -> categoryMapper.toResponse(category, topicCounts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    public CategoryResponse getBySlug(String slug) {
        Category category = categoryRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Category", slug));
        return categoryMapper.toResponse(category, topicRepository.countByCategoryId(category.getId()));
    }
}
