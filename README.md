# SpringMaster

**SpringMaster** is a personal revision platform for **Spring Boot, Spring Data JPA, Hibernate and Spring Security**.
It is not a course and not a tutorial: it is a focused tool to review concise topic summaries, study
real Mermaid diagrams, drill yourself with interactive quizzes and code challenges, rehearse interview
questions and track what you know and what needs another pass.

## What you can do

- Review **8 categories / 30+ topics** with short explanations, key concepts, annotations, code examples,
  common mistakes, interview questions and Mermaid diagrams.
- Explore diagrams in a viewer with zoom, pan, navigation and fullscreen.
- Configure **quizzes** (5 / 10 / 15 questions, Easy / Medium / Hard / Mixed, one or several categories,
  timed or untimed) mixing 7 question types, then review scored results, explanations and suggested revisions.
- Solve **code challenges**: analyze code, identify annotations, predict behavior, spot configuration mistakes,
  reason about security flows and fix JPA relationship bugs.
- Practise **interview questions** by section (Junior Java, Spring Boot, Spring Security, JPA & Hibernate,
  Backend scenarios) and reveal a suggested answer after attempting.
- Track **progress**: completed topics, average score, best / weakest category, recent attempts, weak topics
  and revision history.
- Manage content through an **admin area** protected by role-based authorization.

## Technology stack

| Layer | Technology |
|---|---|
| Backend | Java 17 (built with JDK 21 `--release 17`), Spring Boot 3.5.x, Spring Security 6, Spring Data JPA, Hibernate 6, MySQL 8, Flyway, JWT (jjwt), springdoc OpenAPI, Maven |
| Frontend | Angular 19 (standalone components, signals, reactive forms), TypeScript, Tailwind CSS 3, Mermaid 11, Chart.js, highlight.js |
| Testing | JUnit 5, Mockito, MockMvc, Spring Security Test, Testcontainers (MySQL 8); Angular TestBed + Jasmine/Karma |
| Infrastructure | Docker Compose (MySQL, backend, nginx-served frontend), Git / GitHub |

## Repository layout

```
springmaster/
├── backend/                 Spring Boot REST API
├── frontend/                Angular 19 single-page application
├── docs/
│   ├── architecture.md      System architecture and design decisions
│   └── database.md          Relational model, ER diagram, constraints
├── docker-compose.yml       MySQL + backend + frontend
└── README.md
```

## Documentation

- [Architecture](docs/architecture.md)
- [Database design and ER diagram](docs/database.md)

## Build status

The project is built incrementally in six phases. See [docs/architecture.md](docs/architecture.md#roadmap)
for the roadmap and current delivery state. Setup and run instructions are completed in the final phase.
