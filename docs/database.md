# SpringMaster — Database Design

MySQL 8, InnoDB, `utf8mb4`. The schema is owned by **Flyway** (`backend/src/main/resources/db/migration`);
Hibernate validates entities against it (`ddl-auto=validate`). All timestamps are UTC `DATETIME(6)`.
Enumerations are stored as `VARCHAR` with `CHECK` constraints (portable, explicit, JPA `@Enumerated(STRING)`).

## 1. ER diagram

```mermaid
erDiagram
    ROLES ||--o{ USER_ROLES : assigned_to
    USERS ||--o{ USER_ROLES : holds

    CATEGORIES ||--o{ TOPICS : contains
    TOPICS ||--o{ TOPIC_DIAGRAMS : illustrated_by
    TOPICS ||--o{ QUESTIONS : includes
    TOPICS ||--o{ CODE_CHALLENGES : covers
    TOPICS ||--o{ INTERVIEW_QUESTIONS : relates_to
    TOPICS ||--o{ QUIZ_TOPICS : tagged_in
    QUIZZES ||--o{ QUIZ_TOPICS : gathers
    CATEGORIES ||--o{ QUIZZES : presets
    QUESTIONS ||--|{ ANSWER_OPTIONS : offers

    USERS ||--o{ QUIZ_ATTEMPTS : takes
    QUIZZES ||--o{ QUIZ_ATTEMPTS : instantiated_as
    QUIZ_ATTEMPTS ||--|{ QUIZ_ATTEMPT_CATEGORIES : filters_on
    CATEGORIES ||--o{ QUIZ_ATTEMPT_CATEGORIES : selected_in
    QUIZ_ATTEMPTS ||--|{ QUESTION_ATTEMPTS : contains
    QUESTIONS ||--o{ QUESTION_ATTEMPTS : answered_as
    QUESTION_ATTEMPTS ||--o{ QUESTION_ATTEMPT_SELECTED_OPTIONS : selects
    ANSWER_OPTIONS ||--o{ QUESTION_ATTEMPT_SELECTED_OPTIONS : chosen_as

    USERS ||--o{ TOPIC_PROGRESS : tracks
    TOPICS ||--o{ TOPIC_PROGRESS : tracked_by
    USERS ||--o{ REVISION_EVENTS : records

    CODE_CHALLENGES ||--|{ CODE_CHALLENGE_OPTIONS : offers
    USERS ||--o{ CODE_CHALLENGE_ATTEMPTS : attempts
    CODE_CHALLENGES ||--o{ CODE_CHALLENGE_ATTEMPTS : attempted_as
    CODE_CHALLENGE_OPTIONS ||--o{ CODE_CHALLENGE_ATTEMPTS : selected_in

    INTERVIEW_QUESTIONS ||--o{ INTERVIEW_PRACTICE_ATTEMPTS : practised_as
    USERS ||--o{ INTERVIEW_PRACTICE_ATTEMPTS : rates
    CATEGORIES ||--o{ INTERVIEW_QUESTIONS : groups

    ROLES {
        bigint id PK
        varchar name UK "ROLE_USER, ROLE_ADMIN"
    }
    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password "BCrypt hash"
        boolean enabled
        datetime created_at
        datetime updated_at
    }
    USER_ROLES {
        bigint user_id PK,FK
        bigint role_id PK,FK
    }
    CATEGORIES {
        bigint id PK
        varchar name UK
        varchar slug UK
        varchar description
        varchar icon
        varchar color
        int display_order
        datetime created_at
        datetime updated_at
    }
    TOPICS {
        bigint id PK
        bigint category_id FK
        varchar title
        varchar slug UK
        text short_explanation
        json key_concepts
        json important_annotations
        longtext code_example
        json common_mistakes
        varchar difficulty "EASY, MEDIUM, HARD"
        int estimated_minutes
        int display_order
        datetime created_at
        datetime updated_at
    }
    TOPIC_DIAGRAMS {
        bigint id PK
        bigint topic_id FK
        varchar title
        varchar description
        varchar diagram_type
        mediumtext mermaid_code
        int display_order
        datetime created_at
        datetime updated_at
    }
    QUIZZES {
        bigint id PK
        varchar title
        varchar slug UK
        varchar description
        bigint category_id FK "nullable"
        varchar difficulty "nullable = mixed"
        int question_count
        boolean timed
        int time_limit_seconds "nullable"
        boolean active
        datetime created_at
        datetime updated_at
    }
    QUIZ_TOPICS {
        bigint quiz_id PK,FK
        bigint topic_id PK,FK
    }
    QUESTIONS {
        bigint id PK
        bigint topic_id FK
        varchar type "7 question types"
        varchar difficulty "EASY, MEDIUM, HARD"
        text statement
        text code_snippet "nullable"
        text explanation
        datetime created_at
        datetime updated_at
    }
    ANSWER_OPTIONS {
        bigint id PK
        bigint question_id FK
        varchar option_key "A..E"
        text text
        boolean correct
        varchar explanation "why right/wrong"
        int display_order
    }
    QUIZ_ATTEMPTS {
        bigint id PK
        bigint user_id FK
        bigint quiz_id FK "nullable for custom"
        varchar difficulty "nullable = mixed"
        int question_count
        boolean timed
        int time_limit_seconds "nullable"
        varchar status "IN_PROGRESS, SUBMITTED, EXPIRED"
        datetime started_at
        datetime submitted_at "nullable"
        int duration_seconds "nullable"
        int correct_count
        int incorrect_count
        int total_questions
        decimal score_percent
    }
    QUIZ_ATTEMPT_CATEGORIES {
        bigint quiz_attempt_id PK,FK
        bigint category_id PK,FK
    }
    QUESTION_ATTEMPTS {
        bigint id PK
        bigint quiz_attempt_id FK
        bigint question_id FK
        int position
        boolean correct
        decimal points
        datetime answered_at "nullable"
    }
    QUESTION_ATTEMPT_SELECTED_OPTIONS {
        bigint question_attempt_id PK,FK
        bigint answer_option_id PK,FK
    }
    TOPIC_PROGRESS {
        bigint id PK
        bigint user_id FK
        bigint topic_id FK
        boolean completed
        datetime completed_at "nullable"
        datetime last_reviewed_at "nullable"
        int review_count
    }
    REVISION_EVENTS {
        bigint id PK
        bigint user_id FK
        varchar event_type
        bigint topic_id FK "nullable"
        bigint reference_id "nullable, polymorphic"
        json metadata "nullable"
        datetime created_at
    }
    CODE_CHALLENGES {
        bigint id PK
        bigint topic_id FK "nullable"
        varchar title
        varchar slug UK
        text description
        varchar challenge_type "6 challenge types"
        varchar difficulty
        mediumtext code_snippet
        varchar language
        varchar hint "nullable"
        text solution_explanation
        int display_order
        datetime created_at
        datetime updated_at
    }
    CODE_CHALLENGE_OPTIONS {
        bigint id PK
        bigint challenge_id FK
        varchar option_key "A..D"
        text text
        boolean correct
        varchar explanation
        int display_order
    }
    CODE_CHALLENGE_ATTEMPTS {
        bigint id PK
        bigint user_id FK
        bigint challenge_id FK
        bigint selected_option_id FK
        boolean correct
        datetime attempted_at
    }
    INTERVIEW_QUESTIONS {
        bigint id PK
        bigint topic_id FK "nullable"
        bigint category_id FK "nullable"
        varchar section "JUNIOR_JAVA, SPRING_BOOT, SPRING_SECURITY, JPA_HIBERNATE, SCENARIO_BACKEND"
        varchar difficulty
        text question
        text suggested_answer
        json key_points
        int display_order
    }
    INTERVIEW_PRACTICE_ATTEMPTS {
        bigint id PK
        bigint user_id FK
        bigint interview_question_id FK
        varchar confidence "NEEDS_REVIEW, GOOD, EASY"
        datetime practiced_at
    }
```

## 2. Table reference and constraints

### Identity and access

| Table | Purpose | Constraints and indexes |
|---|---|---|
| `roles` | Role catalog (`ROLE_USER`, `ROLE_ADMIN`) | `UNIQUE(name)` |
| `users` | Accounts | `UNIQUE(username)`, `UNIQUE(email)`; password stores a BCrypt hash only |
| `user_roles` | Many-to-many user ↔ role | Composite PK `(user_id, role_id)`, `ON DELETE CASCADE` |

### Learning content

| Table | Purpose | Constraints and indexes |
|---|---|---|
| `categories` | The 8 fixed revision categories | `UNIQUE(name)`, `UNIQUE(slug)`; `display_order` drives UI ordering |
| `topics` | Revision sheets (summary, concepts, annotations, code, mistakes) | FK `category_id`; `UNIQUE(slug)`; `idx_topics_category`, `idx_topics_difficulty`; JSON arrays for `key_concepts`, `important_annotations`, `common_mistakes`; CHECK on `difficulty` |
| `topic_diagrams` | One or more Mermaid diagrams per topic | FK `topic_id ON DELETE CASCADE`; `idx_diagrams_topic`; `UNIQUE(topic_id, title)` |
| `quizzes` | Preset quiz definitions (category revisions) | `UNIQUE(slug)`; nullable `category_id`; CHECK `question_count > 0`; CHECK on `difficulty` |
| `quiz_topics` | Many-to-many preset quiz ↔ topic | Composite PK, cascades both sides |
| `questions` | Quiz question bank | FK `topic_id`; `idx_questions_topic`, `idx_questions_difficulty`, `idx_questions_type`; CHECK `type`, CHECK `difficulty` |
| `answer_options` | Options + correctness + per-option explanation | FK `question_id ON DELETE CASCADE`; `UNIQUE(question_id, option_key)`; `idx_options_question` |

### Quiz attempts and review

| Table | Purpose | Constraints and indexes |
|---|---|---|
| `quiz_attempts` | One quiz session per user with config snapshot and score | FKs `user_id`, nullable `quiz_id`; `idx_attempts_user_submitted (user_id, submitted_at)`, `idx_attempts_status`; CHECK `status`, `difficulty`, `question_count > 0`, `score_percent BETWEEN 0 AND 100` |
| `quiz_attempt_categories` | Categories selected for a custom attempt | Composite PK, FK cascades |
| `question_attempts` | Per-question slot in an attempt: position, correctness, points | FKs attempt + question; `UNIQUE(quiz_attempt_id, position)`, `UNIQUE(quiz_attempt_id, question_id)`; `idx_qa_question` |
| `question_attempt_selected_options` | Selected options for a question attempt | Composite PK `(question_attempt_id, answer_option_id)`, cascades |

An unanswered question is stored with zero selected options and `correct = false`. A multiple-select question is
correct only if the selected set equals the set of options flagged `correct = true`.

### Progress, challenges and interview practice

| Table | Purpose | Constraints and indexes |
|---|---|---|
| `topic_progress` | Per-user topic completion and revision count | `UNIQUE(user_id, topic_id)`; `idx_progress_topic`; `completed_at` set when marked complete |
| `revision_events` | Append-only activity history for timeline display | `idx_events_user_created (user_id, created_at)`; nullable `topic_id` |
| `code_challenges` | Code analysis / bug finding exercises with snippet | `UNIQUE(slug)`; nullable `topic_id`; CHECK `challenge_type`, CHECK `difficulty`; `idx_challenges_topic` |
| `code_challenge_options` | Multiple-choice answers for challenges | `UNIQUE(challenge_id, option_key)`; `ON DELETE CASCADE` |
| `code_challenge_attempts` | Each submitted challenge answer | FKs user, challenge, selected option; `idx_challenge_attempts_user` |
| `interview_questions` | Open interview questions with suggested answers and key points | Nullable FKs topic/category; `idx_interview_section`; CHECK `section` |
| `interview_practice_attempts` | Self-rating after revealing an answer | FKs user + question; `idx_interview_attempts_user_question (user_id, interview_question_id)`; CHECK `confidence` |

## 3. Normalization notes

- **3NF by construction**: no repeating groups (arrays are JSON only where they are display-only lists owned by
  the parent), no transitive dependencies. Category name lives only in `categories`; topic belongs to exactly
  one category.
- **Attempt snapshots are intentional**: `question_count`, `difficulty`, `timed`, `time_limit_seconds` and the
  selected categories are copied onto `quiz_attempts` so history remains accurate even if preset configuration
  or content changes later.
- **Options are normalized** (`answer_options`, `question_attempt_selected_options`) rather than CSV/JSON columns,
  which makes set-equality evaluation and per-option analytics straightforward SQL.
- **`revision_events.reference_id`** is a deliberate polymorphic pointer (attempt id, challenge id, interview
  question id) interpreted together with `event_type`; it is not a foreign key to allow a single unified timeline.
- **Deletion policy**: content that is referenced by attempts is not hard-deleted by admin operations (topics,
  questions, challenges are deactivated/excluded via their owning category or blocked with 409 Conflict if
  attempts exist); child content (`answer_options`, `topic_diagrams`, options) cascades from its parent.

## 4. Seed data conventions

- 8 categories, 30+ topics across **Spring Boot Fundamentals, Spring MVC and REST, Spring Data JPA, Hibernate,
  Spring Security, JWT Authentication, Testing, Advanced Spring Concepts**.
- Every major topic carries at least one Mermaid diagram covering IoC/DI, bean lifecycle, auto-configuration,
  MVC/REST flow, JPA relationships, Hibernate lifecycle, lazy/eager loading, N+1, transactions, security filter
  chain, JWT flow, SecurityContext, role authorization, CORS/CSRF.
- 160 auto-graded questions across Spring Boot, MVC/REST, JPA/Hibernate, Spring Security, JWT and Testing, each
  with correct answer(s), a global explanation and an explanation for every option. No duplicate statements.
- Code challenges and interview questions are tagged to categories/topics for cross-linking.
