package com.springmaster.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.springmaster.dto.quiz.QuizResponse;
import com.springmaster.entity.Category;
import com.springmaster.entity.Quiz;
import com.springmaster.entity.Topic;
import com.springmaster.enums.Difficulty;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.mapper.QuizMapper;
import com.springmaster.repository.QuizRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

    @Mock
    private QuizRepository quizRepository;

    private QuizService quizService;
    private Category category;
    private Topic securityTopic;
    private Topic jwtTopic;

    @BeforeEach
    void setUp() {
        quizService = new QuizService(quizRepository, new QuizMapper());
        category = Category.builder()
                .id(3L)
                .name("Spring Security")
                .slug("spring-security")
                .icon("shield")
                .color("#6366f1")
                .displayOrder(3)
                .build();
        securityTopic = Topic.builder()
                .id(20L)
                .category(category)
                .title("Method Security")
                .slug("method-security")
                .displayOrder(2)
                .build();
        jwtTopic = Topic.builder()
                .id(19L)
                .category(category)
                .title("JWT Filter")
                .slug("jwt-filter")
                .displayOrder(1)
                .build();
    }

    @Test
    void listActiveMapsPresetsWithOrderedTopics() {
        Quiz quiz = Quiz.builder()
                .id(7L)
                .title("Spring Security Core Drill")
                .slug("spring-security-core-drill")
                .description("Filter chain through CSRF")
                .category(category)
                .difficulty(Difficulty.MEDIUM)
                .questionCount(20)
                .timed(true)
                .timeLimitSeconds(1200)
                .active(true)
                .topics(new HashSet<>(Set.of(securityTopic, jwtTopic)))
                .build();
        when(quizRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(quiz));

        List<QuizResponse> result = quizService.listActive();

        assertThat(result).hasSize(1);
        QuizResponse response = result.get(0);
        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.title()).isEqualTo("Spring Security Core Drill");
        assertThat(response.slug()).isEqualTo("spring-security-core-drill");
        assertThat(response.description()).isEqualTo("Filter chain through CSRF");
        assertThat(response.category().id()).isEqualTo(3L);
        assertThat(response.category().name()).isEqualTo("Spring Security");
        assertThat(response.category().slug()).isEqualTo("spring-security");
        assertThat(response.category().icon()).isEqualTo("shield");
        assertThat(response.category().color()).isEqualTo("#6366f1");
        assertThat(response.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(response.questionCount()).isEqualTo(20);
        assertThat(response.timed()).isTrue();
        assertThat(response.timeLimitSeconds()).isEqualTo(1200);
        assertThat(response.topics()).extracting("slug").containsExactly("jwt-filter", "method-security");
        assertThat(response.topics()).extracting("id").containsExactly(19L, 20L);
    }

    @Test
    void listActiveHandlesCategorylessMixedPreset() {
        Quiz quiz = Quiz.builder()
                .id(9L)
                .title("Mixed")
                .slug("mixed")
                .description("Everything")
                .questionCount(20)
                .timed(false)
                .active(true)
                .topics(new HashSet<>())
                .build();
        when(quizRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(quiz));

        List<QuizResponse> result = quizService.listActive();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).category()).isNull();
        assertThat(result.get(0).difficulty()).isNull();
        assertThat(result.get(0).timeLimitSeconds()).isNull();
        assertThat(result.get(0).topics()).isEmpty();
    }

    @Test
    void getBySlugReturnsActivePreset() {
        Quiz quiz = Quiz.builder()
                .id(7L)
                .title("Spring Boot Essentials")
                .slug("spring-boot-essentials")
                .description("Core boot")
                .category(category)
                .questionCount(15)
                .timed(true)
                .timeLimitSeconds(900)
                .active(true)
                .topics(new HashSet<>(Set.of(jwtTopic)))
                .build();
        when(quizRepository.findBySlug("spring-boot-essentials")).thenReturn(Optional.of(quiz));

        QuizResponse response = quizService.getBySlug("spring-boot-essentials");

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.slug()).isEqualTo("spring-boot-essentials");
        assertThat(response.topics()).extracting("slug").containsExactly("jwt-filter");
    }

    @Test
    void getBySlugRejectsMissingOrInactivePreset() {
        when(quizRepository.findBySlug("missing")).thenReturn(Optional.empty());
        Quiz inactive = Quiz.builder()
                .id(8L)
                .title("Hidden")
                .slug("hidden")
                .questionCount(5)
                .timed(false)
                .active(false)
                .build();
        when(quizRepository.findBySlug("hidden")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> quizService.getBySlug("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Quiz not found: missing");
        assertThatThrownBy(() -> quizService.getBySlug("hidden"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Quiz not found: hidden");
    }
}
