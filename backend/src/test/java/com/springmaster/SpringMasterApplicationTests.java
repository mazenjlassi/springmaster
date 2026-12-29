package com.springmaster;

import static org.assertj.core.api.Assertions.assertThat;

import com.springmaster.support.MySqlTestSupport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "app.seed.enabled=false")
@Import(MySqlTestSupport.class)
class SpringMasterApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoadsAndFlywayAppliesInitialSchema() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name",
                String.class);

        assertThat(tables).contains(
                "users", "roles", "user_roles", "categories", "topics", "topic_diagrams",
                "quizzes", "quiz_topics", "questions", "answer_options",
                "quiz_attempts", "quiz_attempt_categories", "question_attempts",
                "question_attempt_selected_options", "topic_progress", "revision_events",
                "code_challenges", "code_challenge_options", "code_challenge_attempts",
                "interview_questions", "interview_practice_attempts");
        Integer migrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(migrations).isEqualTo(1);
    }
}
