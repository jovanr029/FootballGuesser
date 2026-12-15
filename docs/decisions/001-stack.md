# 001: Technology stack

- **Status:** Accepted by the PO on 2026-12-13/14
- **Date:** 2026-12-14

## Context

ScoreCall runs on Salesforce (Developer Edition orgs, Experience Cloud site for friends). FootballGuesser rebuilds it as an ordinary web app with the same game rules, both to remove the platform limits (5 MB data storage, site licences, guest-user restrictions) and as a learning project for Spring Boot and React.

## Decision

| Area          | Choice                                                                                   | Notes                                                                                                                                            |
| ------------- | ---------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| Language      | Java 25 (LTS, Temurin)                                                                    |                                                                                                                                                  |
| Framework     | Spring Boot 4.2                                                                           | Current stable line on 2026-12-14                                                                                                                 |
| Build         | Gradle 9 via the wrapper, **Kotlin DSL**                                                  | Typed build scripts with IDE completion; Gradle's default for new builds. No global Gradle install                                               |
| Persistence   | Spring Data JPA (Hibernate) + **Flyway** migrations, PostgreSQL 18                         | Flyway owns the schema; Hibernate only validates it                                                                                              |
| Auth          | **Own Spring Security**: server-side sessions, BCrypt password hashes, sign-up with invite code | No external auth provider (one less service and account; small, trusted user group)                                                            |
| Frontend      | React 19 + Vite 8 + TypeScript                                                            | Single-page app; talks to the backend's JSON API                                                                                                 |
| Lint / format | ESLint + Prettier                                                                         | **TypeScript is pinned to 6.0.x** because `typescript-eslint` doesn't support TypeScript 7 (the native compiler) yet. The new Vite template uses oxlint for that reason; revisit when `typescript-eslint` supports TS 7 |
| Tests         | JUnit 5 + AssertJ + **Testcontainers** (real Postgres in Docker); Vitest + Testing Library | No in-memory database: tests run against the same Postgres version as production                                                                 |
| Local DB      | Postgres in Docker Desktop via `docker-compose.yml`                                        |                                                                                                                                                  |
| Repo          | Monorepo: `backend/` + `frontend/`, one CI workflow                                       | One PR can change API and UI together                                                                                                            |
| Base package  | `io.github.jovanr029.footballguesser`                                                     | Reverse of a domain the owner controls (the GitHub namespace)                                                                                    |

## Consequences

- Docker must be running for the backend tests (Testcontainers) and for local development.
- Things Salesforce did for us must now be built: login and sessions, record ownership and privacy (see [data-model.md](../data-model.md)), scheduling (see [fixture-sync.md](../fixture-sync.md)), and an admin UI where needed.
- ScoreCall's Apex tests are the checklist of edge cases to port to JUnit.
