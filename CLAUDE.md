# FootballGuesser

Premier League score-prediction game for the product owner and their friends. Each gameweek, players predict the score of every match. It is a rebuild of ScoreCall (Salesforce, `jovanr029/ScoreCall`) as a Spring Boot + React web app, with the same game rules.

This is also a **learning project**: the user is an experienced Salesforce/Apex developer who is new to Spring Boot and React.

## Game rules (summary)

Full rules: [docs/game-rules.md](docs/game-rules.md). Data model: [docs/data-model.md](docs/data-model.md).

- **Correct outcome** (home win / draw / away win): 3 points. **Exact score**: +5 bonus, so 8 in total. A correctly predicted draw counts as a correct outcome.
- **Deadline:** 1 hour before the gameweek's first kickoff. After that the whole gameweek is locked, and **once locked, always locked**.
- Postponed matches: predictions are voided (0 points). A rescheduled match belongs to the gameweek in which it is **actually played** (by kickoff date, never the API matchday).
- Everyone's predictions are visible only after the deadline, **enforced on the server**.
- Leaderboard: points, then exact scores, then a shared place (1, 2, 2, 4).
- Season table prediction: 20 / 15 / 10 / 5 / 0 per team by distance from the final position.

## Stack

| Part     | Tech                                                                                   |
| -------- | -------------------------------------------------------------------------------------- |
| Backend  | Java 25, Spring Boot 4.2, Gradle 9 (wrapper, Kotlin DSL), Spring Data JPA, Flyway, Spring Security (sessions + BCrypt) |
| Frontend | React 19, Vite 8, TypeScript 6, Vitest + Testing Library, ESLint + Prettier             |
| Database | PostgreSQL 18 (Docker locally, Neon in production)                                       |
| Data     | football-data.org API v4, free plan                                                      |
| Hosting  | $0/month target, see [docs/decisions/002-hosting.md](docs/decisions/002-hosting.md)      |

Why each choice: [docs/decisions/001-stack.md](docs/decisions/001-stack.md).

## Layout

```
backend/    Spring Boot app   (package io.github.jovanr029.footballguesser)
frontend/   React + Vite app  (dev server proxies /api to the backend)
docs/       rules, data model, fixture sync, decision records
docker-compose.yml   local Postgres; credentials from .env
```

## Workflow

1. Every piece of work is a GitHub issue on the **FootballGuesser** project board.
2. Branch off `main`: `feature/<issue#>-<short-name>`, `fix/...` or `chore/...`.
3. **Review gate:** Claude creates or edits the files, then stops and lists what changed. The user reviews them in their editor (IntelliJ or VS Code diff).
4. **Commit gate:** commit only after the user says so.
5. **PR gate:** push and open the PR only after a separate go-ahead. CI must pass.
6. The user merges.

Never chain write → commit → push → PR in one go unless the user explicitly asks for it. Don't commit directly to `main` (it's protected). Anything outward-facing (repo settings, issues, deploys, signing up for services) needs the user's OK first.

## Roles

- The user is the **product owner** and a **co-developer**.
- Claude builds backend, frontend, CI and tooling, and **explains the non-obvious parts** as it goes: dependency injection, JPA and transactions, Spring Security, React hooks and state, testing patterns. Relate them to Apex/LWC equivalents where it helps.
- The user may take over individual stories. Then Claude guides and reviews instead of writing the code.

## Conventions

- Line endings are LF (`.gitattributes`); `.bat`/`.cmd` stay CRLF.
- **Secrets** (DB passwords, API keys, invite code) only in `.env` (gitignored), environment variables or GitHub secrets. Never commit, log or print them. `.env.example` lists the names.
- **Backend**
  - Package by feature (`health/`, later `prediction/`, `scoring/`, ...), plus `config/`.
  - Constructor injection only (no field `@Autowired` in production code).
  - **Flyway owns the schema** (`src/main/resources/db/migration/V<n>__<description>.sql`). Hibernate runs with `ddl-auto: validate`. Never edit a migration that has been merged; add a new one.
  - Game rules are enforced in the backend (services), never only in the UI.
  - Tests: JUnit 5 + AssertJ. Pure logic (scoring, gameweek assignment) gets plain unit tests; anything touching the DB or HTTP uses `@SpringBootTest` + Testcontainers (real Postgres). Port the edge cases from ScoreCall's Apex tests (`ScoringServiceTest`, `GameweekAssignerTest`, `PredictionStatusServiceTest`, `LeaderboardControllerTest`, ...).
- **Frontend**
  - Function components and hooks. API calls in `src/api/`, typed to mirror the backend DTOs.
  - Tests next to the code (`*.test.tsx`), Vitest + Testing Library; stub `fetch`, never call a real backend.
  - Prettier formats, ESLint finds bugs; both must be clean.

## Commands (Windows, PowerShell, from the repo root)

```powershell
# One-time: create your local .env and fill in a password
Copy-Item .env.example .env

# Database
docker compose up -d          # start Postgres
docker compose ps             # should show "healthy"
docker compose down           # stop (data kept); add -v to wipe it

# Backend (http://localhost:8080) - needs Docker running for the tests
cd backend
.\gradlew.bat bootRun
.\gradlew.bat test
.\gradlew.bat build           # compile + tests + jar

# Frontend (http://localhost:5173)
cd frontend
npm install
npm run dev
npm test
npm run lint
npm run format:check          # npm run format to fix
npm run build
```
