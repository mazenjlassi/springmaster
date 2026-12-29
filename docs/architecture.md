# SpringMaster — Architecture

## 1. Purpose and scope

SpringMaster is a **personal revision platform** for backend Java/Spring knowledge. It deliberately avoids
long lessons or guided tutorials. Every piece of content is revision-sized: a concise summary, a diagram,
a quiz, a challenge or an interview question. All activity feeds a per-user progress model.

Functional modules:

| Module | Description |
|---|---|
| Dashboard | Totals, completed topics, quiz count, average score, best/weakest category, recent attempts, overall progress |
| Topics | Browse categories → topics; read summary, concepts, annotations, code example, mistakes, related quizzes |
| Diagrams | Mermaid diagrams attached to topics, rendered with zoom, pan, navigation and fullscreen |
| Quiz engine | Configurable, randomized, timed or untimed quizzes mixing 7 question types, with full review |
| Code challenges | Analyze code, identify annotations, predict behavior, spot configuration/security/JPA bugs |
| Interview practice | Question bank by section with hidden suggested answers and self-assessment |
| Progress | Attempts, scores, topic completion, strong/weak topics, revision history and charts |
| Admin | CRUD for categories, topics, diagrams, questions, challenges and interview questions (`ROLE_ADMIN`) |

## 2. System architecture

```mermaid
flowchart LR
    subgraph Client["Browser"]
        SPA["Angular 19 SPA<br/>standalone components, signals<br/>Tailwind, Mermaid, Chart.js"]
    end

    subgraph Edge["Docker network"]
        NGX["nginx<br/>static SPA + /api reverse proxy"]
    end

    subgraph Backend["Spring Boot 3.5 application"]
        SEC["Spring Security 6 filter chain<br/>JWT authentication + method authorization"]
        WEB["REST controllers<br/>/api/v1/**"]
        SVC["Service layer<br/>@Transactional business logic"]
        REPO["Spring Data JPA repositories"]
        EXC["@RestControllerAdvice<br/>problem-style JSON errors"]
        DOC["springdoc OpenAPI / Swagger UI"]
    end

    DB[("MySQL 8")]
    VOL["Docker volume<br/>mysql-data"]

    SPA -->|HTTPS/HTTP JSON| NGX
    NGX -->|/api| SEC
    SEC --> WEB
    WEB --> SVC
    SVC --> REPO
    REPO -->|Hibernate 6 / JDBC| DB
    DB --- VOL
    WEB -.-> EXC
    DOC -.-> WEB
```

Key decisions:

- **Monorepo** (`backend/`, `frontend/`, `docs/`) so API, UI and documentation evolve and version together.
- **Stateless API** authenticated with a signed JWT (HS256) carried in the `Authorization: Bearer` header.
  No server session is created; `SecurityContext` is populated per request by a JWT filter.
- **DTOs only at the boundary.** JPA entities are never serialized; request/response records are validated with
  Bean Validation and converted through dedicated mappers.
- **Flyway owns the schema.** Hibernate runs with `ddl-auto=validate`; content is seeded by an idempotent
  Java seeder reading JSON resources from `backend/src/main/resources/seed/`.
- **MySQL 8 everywhere** (local Docker, Testcontainers tests, production compose) to avoid H2/MySQL dialect drift.
- **Frontend calls `/api` through a reverse proxy** in Docker; in development `ng serve` proxies `/api` to
  `http://localhost:8080`.

## 3. Backend architecture

Base package: `com.springmaster`.

```
com.springmaster
├── SpringMasterApplication
├── config          OpenAPI, CORS, password encoder, JWT properties, data seeding
├── controller      REST controllers (thin: validation + delegation)
├── service         transactional business logic, quiz generation/evaluation, progress analytics
├── repository      Spring Data JPA repositories (+ specifications for filtering)
├── entity          JPA entities mapped to the Flyway-managed schema
├── dto             immutable request/response records grouped by feature
├── mapper          explicit entity ↔ DTO mapping components
├── security        JWT service, authentication filter, entry point/access denied handlers, user details
├── exception       domain exceptions + global exception handler
└── enums           Difficulty, QuestionType, ChallengeType, InterviewSection, RoleName, attempt statuses…
```

### 3.1 Layering rules

1. **Controllers** contain no business logic. They resolve the authenticated user, validate input
   (`@Valid`) and call one service method.
2. **Services** own transactions (`@Transactional` read-only for queries), authorization-sensitive rules,
   randomization, evaluation and aggregation. They never return entities to controllers.
3. **Repositories** are Spring Data JPA interfaces. Dynamic filtering uses derived queries, `@Query` or
   `Specification` where needed; list endpoints accept `Pageable` (pagination + sorting).
4. **Mappers** convert entities to DTOs explicitly, fetching lazy relations inside the service transaction
   (or via `@EntityGraph` / fetch joins) to avoid `LazyInitializationException` and N+1 queries.

### 3.2 Error handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) maps:

| Exception | HTTP status |
|---|---|
| `MethodArgumentNotValidException`, `ConstraintViolationException`, `MethodArgumentTypeMismatchException` | 400 with field errors |
| `BadCredentialsException`, `AuthenticationException` | 401 |
| `AccessDeniedException` | 403 |
| `ResourceNotFoundException` | 404 |
| `ConflictException` (duplicate slug/name, already answered, attempt already submitted) | 409 |
| `QuizExpiredException` / `InvalidQuizSubmissionException` | 422 |
| Anything else | 500 without leaking internals |

All error bodies share one shape: `{ timestamp, status, error, message, path, fieldErrors? }`.

### 3.3 Security model

- Endpoints `/api/v1/auth/register`, `/api/v1/auth/login`, `/v3/api-docs/**`, `/swagger-ui/**`,
  `/actuator/health` are public. All other endpoints require a valid JWT.
- Passwords are hashed with BCrypt.
- Roles: `ROLE_USER`, `ROLE_ADMIN`. Admin endpoints (`/api/v1/admin/**`) are protected both by URL rules and
  `@PreAuthorize("hasRole('ADMIN')")` (defense in depth).
- JWT contains `sub` (user id), `username`, `roles`, `iat`, `exp`. Invalid/expired tokens yield 401 JSON via
  a custom `AuthenticationEntryPoint`; missing roles yield 403 JSON via `AccessDeniedHandler`.
- CORS is restricted to configured origins (default: local frontend origins).
- Quiz attempt endpoints verify ownership (`attempt.userId == currentUser.id`); progress endpoints are always
  scoped to the authenticated user.

### 3.4 Quiz engine design

```mermaid
sequenceDiagram
    actor U as User
    participant UI as Angular Quiz Session
    participant API as QuizController
    participant S as QuizService
    participant DB as MySQL

    U->>UI: Choose size, difficulty, categories, timed mode
    UI->>API: POST /api/v1/quizzes/attempts (config)
    API->>S: startAttempt(user, config)
    S->>DB: Select randomized question IDs matching filters
    S->>DB: Persist QuizAttempt (IN_PROGRESS) + positions + categories
    S-->>UI: Attempt with questions and options (no correctness flags)
    U->>UI: Answer questions / timer expires
    UI->>API: POST /api/v1/quizzes/attempts/{id}/submit (answers)
    API->>S: submitAttempt(user, id, answers)
    S->>DB: Load attempt + questions + correct options
    S->>S: Evaluate answers (exact-set match per question)
    S->>DB: Persist QuestionAttempts, selected options, score, status=SUBMITTED
    S-->>UI: Result: score, per-question review, explanations, topic breakdown, suggested revisions
```

- **Seven question types**: `MULTIPLE_CHOICE`, `MULTIPLE_SELECT`, `TRUE_FALSE`, `CODE_OUTPUT`, `FIND_BUG`,
  `SCENARIO`, `INTERVIEW`. Every quiz question is auto-gradable through `answer_options`; multiple-select
  requires the exact set of correct options (no partial credit).
- **Question payloads never include correctness** before submission (`AnswerOptionDto` has no `correct` field).
- **Presets** (`quizzes` table) define ready-made category quizzes; custom attempts store their configuration
  snapshot on `quiz_attempts` (`quiz_id` nullable, difficulty nullable = mixed, categories in
  `quiz_attempt_categories`).
- **Timed mode**: the server stores `started_at` and `time_limit_seconds`; the frontend counts down, and
  submission after expiry (plus a small grace period) is rejected with 422. The attempt can be force-submitted
  as expired.
- **Evaluation**: each `question_attempts` row records the question, position, selected options, correctness;
  score = correct / total × 100. Results aggregate by topic to suggest revisions for topics below 70%.
- **Review**: explanations per question and per option, correct/incorrect highlighting, topic performance.
- **History**: attempts are paginated, newest first, with score, duration, configuration and status.

### 3.5 Progress analytics

- `topic_progress` stores per-user completion and review counts; topic completion is explicit ("Mark as revised")
  and repeated reviews increment `review_count`.
- `revision_events` is an append-only activity log (topic viewed/completed, quiz submitted, challenge attempted,
  interview practised) used for the revision timeline.
- Dashboard/progress aggregates (Java + JPQL):
  - totals of topics and quizzes, completed topics, overall progress %;
  - average score across submitted attempts (and best score);
  - best/weakest category by average score over submitted attempts (categories with attempts only);
  - recent attempts (latest 5–10) and full paginated history;
  - weak topics: topics with question accuracy < 70% or attempted but not completed;
  - strong topics: accuracy ≥ 80%.

## 4. Frontend architecture

```
frontend/src/app
├── app.config.ts / app.routes.ts     standalone bootstrap, functional providers, lazy routes
├── core/
│   ├── auth/                         AuthService (signals), token storage, auth/admin guards
│   ├── http/                         jwtInterceptor, errorInterceptor, api models
│   ├── models/                       TypeScript interfaces/DTOs mirrored from backend
│   └── services/                     DashboardService, TopicService, QuizService, ChallengeService, …
├── shared/
│   ├── layout/                       sidebar + topbar shell, responsive mobile drawer
│   ├── code-block/                   syntax highlighting via highlight.js
│   ├── mermaid-viewer/               render + zoom + pan + reset + fullscreen
│   ├── charts/                       Chart.js wrappers (doughnut, bar, line)
│   └── ui/                           badges, progress bars, empty states, pagination
└── features/
    ├── auth/login                    login (and register) reactive form
    ├── dashboard                     KPI cards, progress ring, recent attempts, category averages
    ├── topics/                       categories, category topic list, topic detail (tabs/sections)
    ├── diagrams/                     diagram viewer page linked from topics
    ├── quiz/                         configuration, session (timer, palette, question renderer), results
    ├── challenges/                   list + detail with code, options, explanation
    ├── interview/                    section list, Q&A cards with reveal and self-rating
    ├── progress/                     charts, weak/strong topics, full attempt history
    └── admin/                        content management tables and reactive forms
```

Design principles:

- Standalone components with `ChangeDetectionStrategy.OnPush`; signals for local/state; `rxResource`/services
  for async data where appropriate.
- Reactive forms with typed controls and inline validation messages.
- Functional HTTP interceptors: attach JWT, normalize API errors, redirect to login on 401.
- Route guards: `authGuard` for the shell, `adminGuard` for `/admin`.
- Lazy-loaded feature routes to keep the initial bundle small.
- Tailwind-based design system: slate/indigo developer-tool palette, responsive sidebar, cards with subtle
  borders, readable code blocks (dark surface, JetBrains Mono/fallback monospace), color-blind-safe chart palette.
- Mermaid diagrams are rendered client-side with a custom viewer (wheel zoom, drag pan, +/-/reset buttons,
  diagram navigation, fullscreen via Fullscreen API with CSS fallback).

## 5. Testing strategy

| Scope | Tools | What is verified |
|---|---|---|
| Backend unit/service tests | JUnit 5, Mockito | quiz generation filters, evaluation, scoring, timer rules, progress aggregation, mappers |
| Backend repository tests | `@DataJpaTest` + Testcontainers MySQL 8 + Flyway | constraints, derived queries, randomization filters, aggregation queries |
| Backend controller/security tests | `@WebMvcTest`/`@SpringBootTest` + MockMvc + Security Test | validation errors, status codes, 401/403/ownership checks, JWT flow, admin protection |
| Seed integrity tests | Spring Boot test + Testcontainers or MySQL | counts per category, every question has correct option(s) and explanations, unique statements, diagrams valid |
| Frontend service/component tests | Jasmine + Karma + ChromeHeadless, `HttpTestingController` | API services, guards, interceptor, quiz config/session/results UI, topic/diagram components |

Tests are executed before each commit; results are reported honestly.

## 6. Deployment

`docker-compose.yml` defines:

1. `mysql` — `mysql:8.0`, healthcheck, named volume, database `springmaster`.
2. `backend` — multi-stage build (`maven:3.9-eclipse-temurin-17` → `eclipse-temurin:17-jre`), waits for MySQL,
   runs Flyway + seeder, exposes 8080.
3. `frontend` — multi-stage build (`node:22-alpine` → `nginx:alpine`), nginx serves the Angular build and
   proxies `/api` to `backend:8080`, exposes 80 (mapped to e.g. 4200).

Secrets (JWT secret, DB password, seed passwords) are provided through environment variables; `.env` is ignored.

## 7. Roadmap and delivery state

| Phase | Steps | Status |
|---|---|---|
| 1 | Environment + architecture + database design; backend scaffold; frontend scaffold; Git | In progress |
| 2 | Categories, topics, diagrams APIs; seed content; topic & diagram UI | Planned |
| 3 | Quiz engine, evaluation, results, history, UI | Planned |
| 4 | Code challenges, interview practice, progress tracking, UI | Planned |
| 5 | Authentication & Spring Security, Angular auth + admin UI, integration | Planned |
| 6 | Full test pass, Docker Compose, documentation, final integration | Planned |

Delivery rules: each completed step is verified (build + relevant tests + diff + secret scan), committed with a
Conventional Commit and pushed to `origin/main`.
