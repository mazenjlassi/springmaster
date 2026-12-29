package com.springmaster.service;

import com.springmaster.dto.quiz.QuizResponse;
import com.springmaster.entity.Quiz;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.QuizMapper;
import com.springmaster.repository.QuizRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuizMapper quizMapper;

    public QuizService(QuizRepository quizRepository, QuizMapper quizMapper) {
        this.quizRepository = quizRepository;
        this.quizMapper = quizMapper;
    }

    public List<QuizResponse> listActive() {
        return quizRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(quizMapper::toQuizResponse)
                .toList();
    }

    public QuizResponse getBySlug(String slug) {
        Quiz quiz = quizRepository.findBySlug(slug)
                .filter(Quiz::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", slug));
        return quizMapper.toQuizResponse(quiz);
    }
}
