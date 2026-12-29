-- SpringMaster initial schema (MySQL 8, InnoDB, utf8mb4)
-- Booleans use BIT(1) to match Hibernate's MySQL dialect mapping under ddl-auto=validate.
-- See docs/database.md for the ER diagram and relationship documentation.

-- ---------------------------------------------------------------------------
-- Identity and access
-- ---------------------------------------------------------------------------

CREATE TABLE roles (
    id   BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(30) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE users (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    username   VARCHAR(50)  NOT NULL,
    email      VARCHAR(120) NOT NULL,
    password   VARCHAR(100) NOT NULL,
    enabled    BIT(1)       NOT NULL DEFAULT b'1',
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Learning content
-- ---------------------------------------------------------------------------

CREATE TABLE categories (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(100) NOT NULL,
    slug          VARCHAR(100) NOT NULL,
    description   VARCHAR(500) NULL,
    icon          VARCHAR(50)  NULL,
    color         VARCHAR(20)  NULL,
    display_order INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name),
    CONSTRAINT uk_categories_slug UNIQUE (slug)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE topics (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    category_id           BIGINT       NOT NULL,
    title                 VARCHAR(150) NOT NULL,
    slug                  VARCHAR(160) NOT NULL,
    short_explanation     TEXT         NOT NULL,
    key_concepts          JSON         NOT NULL,
    important_annotations JSON         NOT NULL,
    code_example          LONGTEXT     NOT NULL,
    common_mistakes       JSON         NOT NULL,
    difficulty            VARCHAR(10)  NOT NULL,
    estimated_minutes     INT          NOT NULL DEFAULT 10,
    display_order         INT          NOT NULL DEFAULT 0,
    created_at            DATETIME(6)  NOT NULL,
    updated_at            DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_topics_slug UNIQUE (slug),
    CONSTRAINT fk_topics_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT chk_topics_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    INDEX idx_topics_category (category_id),
    INDEX idx_topics_difficulty (difficulty)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE topic_diagrams (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    topic_id     BIGINT       NOT NULL,
    title        VARCHAR(150) NOT NULL,
    description  VARCHAR(500) NULL,
    diagram_type VARCHAR(40)  NULL,
    mermaid_code MEDIUMTEXT   NOT NULL,
    display_order INT         NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_topic_diagrams_topic_title UNIQUE (topic_id, title),
    CONSTRAINT fk_topic_diagrams_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    INDEX idx_topic_diagrams_topic (topic_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE quizzes (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    title              VARCHAR(150) NOT NULL,
    slug               VARCHAR(160) NOT NULL,
    description        VARCHAR(600) NULL,
    category_id        BIGINT       NULL,
    difficulty         VARCHAR(10)  NULL,
    question_count     INT          NOT NULL,
    timed              BIT(1)       NOT NULL DEFAULT b'0',
    time_limit_seconds INT          NULL,
    active             BIT(1)       NOT NULL DEFAULT b'1',
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quizzes_slug UNIQUE (slug),
    CONSTRAINT fk_quizzes_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL,
    CONSTRAINT chk_quizzes_difficulty CHECK (difficulty IS NULL OR difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_quizzes_question_count CHECK (question_count > 0),
    CONSTRAINT chk_quizzes_time_limit CHECK (time_limit_seconds IS NULL OR time_limit_seconds > 0),
    INDEX idx_quizzes_category (category_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE quiz_topics (
    quiz_id  BIGINT NOT NULL,
    topic_id BIGINT NOT NULL,
    PRIMARY KEY (quiz_id, topic_id),
    CONSTRAINT fk_quiz_topics_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_topics_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE questions (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    topic_id     BIGINT       NOT NULL,
    type         VARCHAR(30)  NOT NULL,
    difficulty   VARCHAR(10)  NOT NULL,
    statement    TEXT         NOT NULL,
    code_snippet TEXT         NULL,
    explanation  TEXT         NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_questions_topic FOREIGN KEY (topic_id) REFERENCES topics (id),
    CONSTRAINT chk_questions_type CHECK (type IN ('MULTIPLE_CHOICE', 'MULTIPLE_SELECT', 'TRUE_FALSE', 'CODE_OUTPUT', 'FIND_BUG', 'SCENARIO', 'INTERVIEW')),
    CONSTRAINT chk_questions_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    INDEX idx_questions_topic (topic_id),
    INDEX idx_questions_difficulty (difficulty),
    INDEX idx_questions_type (type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE answer_options (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    question_id   BIGINT       NOT NULL,
    option_key    VARCHAR(2)   NOT NULL,
    text          TEXT         NOT NULL,
    correct       BIT(1)       NOT NULL DEFAULT b'0',
    explanation   VARCHAR(800) NULL,
    display_order INT          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_answer_options_question_key UNIQUE (question_id, option_key),
    CONSTRAINT fk_answer_options_question FOREIGN KEY (question_id) REFERENCES questions (id) ON DELETE CASCADE,
    INDEX idx_answer_options_question (question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Quiz attempts and review
-- ---------------------------------------------------------------------------

CREATE TABLE quiz_attempts (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    user_id            BIGINT        NOT NULL,
    quiz_id            BIGINT        NULL,
    difficulty         VARCHAR(10)   NULL,
    question_count     INT           NOT NULL,
    timed              BIT(1)        NOT NULL DEFAULT b'0',
    time_limit_seconds INT           NULL,
    status             VARCHAR(20)   NOT NULL DEFAULT 'IN_PROGRESS',
    started_at         DATETIME(6)   NOT NULL,
    submitted_at       DATETIME(6)   NULL,
    duration_seconds   INT           NULL,
    correct_count      INT           NOT NULL DEFAULT 0,
    incorrect_count    INT           NOT NULL DEFAULT 0,
    total_questions    INT           NOT NULL,
    score_percent      DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (id),
    CONSTRAINT fk_quiz_attempts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_attempts_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes (id) ON DELETE SET NULL,
    CONSTRAINT chk_quiz_attempts_difficulty CHECK (difficulty IS NULL OR difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_quiz_attempts_status CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'EXPIRED')),
    CONSTRAINT chk_quiz_attempts_question_count CHECK (question_count > 0),
    CONSTRAINT chk_quiz_attempts_score CHECK (score_percent >= 0 AND score_percent <= 100),
    INDEX idx_attempts_user_submitted (user_id, submitted_at),
    INDEX idx_attempts_status (status),
    INDEX idx_quiz_attempts_quiz (quiz_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE quiz_attempt_categories (
    quiz_attempt_id BIGINT NOT NULL,
    category_id     BIGINT NOT NULL,
    PRIMARY KEY (quiz_attempt_id, category_id),
    CONSTRAINT fk_attempt_categories_attempt FOREIGN KEY (quiz_attempt_id) REFERENCES quiz_attempts (id) ON DELETE CASCADE,
    CONSTRAINT fk_attempt_categories_category FOREIGN KEY (category_id) REFERENCES categories (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE question_attempts (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    quiz_attempt_id BIGINT        NOT NULL,
    question_id     BIGINT        NOT NULL,
    position        INT           NOT NULL,
    correct         BIT(1)        NOT NULL DEFAULT b'0',
    points          DECIMAL(4, 2) NOT NULL DEFAULT 0.00,
    answered_at     DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_question_attempts_slot UNIQUE (quiz_attempt_id, position),
    CONSTRAINT uk_question_attempts_question UNIQUE (quiz_attempt_id, question_id),
    CONSTRAINT fk_question_attempts_attempt FOREIGN KEY (quiz_attempt_id) REFERENCES quiz_attempts (id) ON DELETE CASCADE,
    CONSTRAINT fk_question_attempts_question FOREIGN KEY (question_id) REFERENCES questions (id),
    INDEX idx_question_attempts_question (question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE question_attempt_selected_options (
    question_attempt_id BIGINT NOT NULL,
    answer_option_id    BIGINT NOT NULL,
    PRIMARY KEY (question_attempt_id, answer_option_id),
    CONSTRAINT fk_qa_selected_question_attempt FOREIGN KEY (question_attempt_id) REFERENCES question_attempts (id) ON DELETE CASCADE,
    CONSTRAINT fk_qa_selected_answer_option FOREIGN KEY (answer_option_id) REFERENCES answer_options (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Progress and revision history
-- ---------------------------------------------------------------------------

CREATE TABLE topic_progress (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    user_id          BIGINT      NOT NULL,
    topic_id         BIGINT      NOT NULL,
    completed        BIT(1)      NOT NULL DEFAULT b'0',
    completed_at     DATETIME(6) NULL,
    last_reviewed_at DATETIME(6) NULL,
    review_count     INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_topic_progress_user_topic UNIQUE (user_id, topic_id),
    CONSTRAINT fk_topic_progress_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_topic_progress_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
    INDEX idx_topic_progress_topic (topic_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE revision_events (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    event_type   VARCHAR(30) NOT NULL,
    topic_id     BIGINT      NULL,
    reference_id BIGINT      NULL,
    metadata     JSON        NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_revision_events_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_revision_events_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT chk_revision_events_type CHECK (event_type IN ('TOPIC_VIEWED', 'TOPIC_COMPLETED', 'TOPIC_REVIEWED', 'QUIZ_STARTED', 'QUIZ_SUBMITTED', 'CHALLENGE_ATTEMPTED', 'INTERVIEW_PRACTICED')),
    INDEX idx_events_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Code challenges
-- ---------------------------------------------------------------------------

CREATE TABLE code_challenges (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    topic_id             BIGINT       NULL,
    title                VARCHAR(150) NOT NULL,
    slug                 VARCHAR(160) NOT NULL,
    description          TEXT         NOT NULL,
    challenge_type       VARCHAR(30)  NOT NULL,
    difficulty           VARCHAR(10)  NOT NULL,
    code_snippet         MEDIUMTEXT   NOT NULL,
    language             VARCHAR(20)  NOT NULL DEFAULT 'java',
    hint                 VARCHAR(600) NULL,
    solution_explanation TEXT         NOT NULL,
    display_order        INT          NOT NULL DEFAULT 0,
    created_at           DATETIME(6)  NOT NULL,
    updated_at           DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_code_challenges_slug UNIQUE (slug),
    CONSTRAINT fk_code_challenges_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT chk_code_challenges_type CHECK (challenge_type IN ('ANALYZE_CODE', 'IDENTIFY_ANNOTATIONS', 'PREDICT_BEHAVIOR', 'CONFIG_MISTAKE', 'SECURITY_FLOW', 'FIX_JPA_BUG')),
    CONSTRAINT chk_code_challenges_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    INDEX idx_challenges_topic (topic_id),
    INDEX idx_challenges_difficulty (difficulty)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE code_challenge_options (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    challenge_id  BIGINT       NOT NULL,
    option_key    VARCHAR(2)   NOT NULL,
    text          TEXT         NOT NULL,
    correct       BIT(1)       NOT NULL DEFAULT b'0',
    explanation   VARCHAR(800) NULL,
    display_order INT          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_challenge_options_challenge_key UNIQUE (challenge_id, option_key),
    CONSTRAINT fk_challenge_options_challenge FOREIGN KEY (challenge_id) REFERENCES code_challenges (id) ON DELETE CASCADE,
    INDEX idx_challenge_options_challenge (challenge_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE code_challenge_attempts (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    user_id            BIGINT      NOT NULL,
    challenge_id       BIGINT      NOT NULL,
    selected_option_id BIGINT      NOT NULL,
    correct            BIT(1)      NOT NULL DEFAULT b'0',
    attempted_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_challenge_attempts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_challenge_attempts_challenge FOREIGN KEY (challenge_id) REFERENCES code_challenges (id),
    CONSTRAINT fk_challenge_attempts_option FOREIGN KEY (selected_option_id) REFERENCES code_challenge_options (id),
    INDEX idx_challenge_attempts_user (user_id),
    INDEX idx_challenge_attempts_challenge (challenge_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Interview practice
-- ---------------------------------------------------------------------------

CREATE TABLE interview_questions (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    topic_id          BIGINT       NULL,
    category_id       BIGINT       NULL,
    section           VARCHAR(30)  NOT NULL,
    difficulty        VARCHAR(10)  NOT NULL,
    question          TEXT         NOT NULL,
    suggested_answer  TEXT         NOT NULL,
    key_points        JSON         NOT NULL,
    display_order     INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_interview_questions_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT fk_interview_questions_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL,
    CONSTRAINT chk_interview_questions_section CHECK (section IN ('JUNIOR_JAVA', 'SPRING_BOOT', 'SPRING_SECURITY', 'JPA_HIBERNATE', 'SCENARIO_BACKEND')),
    CONSTRAINT chk_interview_questions_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    INDEX idx_interview_questions_section (section),
    INDEX idx_interview_questions_topic (topic_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE interview_practice_attempts (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    user_id               BIGINT      NOT NULL,
    interview_question_id BIGINT      NOT NULL,
    confidence            VARCHAR(20) NOT NULL,
    practiced_at          DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_interview_attempts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_attempts_question FOREIGN KEY (interview_question_id) REFERENCES interview_questions (id) ON DELETE CASCADE,
    CONSTRAINT chk_interview_attempts_confidence CHECK (confidence IN ('NEEDS_REVIEW', 'GOOD', 'EASY')),
    INDEX idx_interview_attempts_user_question (user_id, interview_question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
