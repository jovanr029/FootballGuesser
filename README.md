# FootballGuesser

A Premier League score-prediction game for a group of friends: predict every match each gameweek, score 3 points for the right outcome and 8 for the exact score, and climb the leaderboard. A Spring Boot + React rebuild of ScoreCall.

- Rules: [docs/game-rules.md](docs/game-rules.md)
- Data model: [docs/data-model.md](docs/data-model.md)
- Decisions: [docs/decisions/](docs/decisions/)

## Status

Walking skeleton: the frontend calls the backend, which checks the database. No game features yet.

## Run it locally (Windows)

You need: **Java 25** (`JAVA_HOME` set), **Node 24**, **Docker Desktop** (running). Gradle is not needed: the wrapper (`gradlew.bat`) downloads the right version.

1. **Configuration:** copy the example and set a password of your choice.

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

2. **Database:** start Postgres 18 in Docker and wait until it is `healthy`.

   ```powershell
   docker compose up -d
   docker compose ps
   ```

3. **Backend** (http://localhost:8080), in its own terminal. It reads `../.env` for the database credentials.

   ```powershell
   cd backend
   .\gradlew.bat bootRun
   ```

   Check: http://localhost:8080/api/health returns `{"status":"UP","database":"PostgreSQL 18.x",...}`.

4. **Frontend** (http://localhost:5173), in another terminal.

   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

   Open http://localhost:5173: the page shows the backend status and the database version. Vite forwards `/api/...` to the backend.

In IntelliJ, open the repo root; import `backend/` as a Gradle project if it isn't detected, and run `FootballGuesserApplication` (working directory `backend/`, so it finds `../.env`).

## Tests

```powershell
cd backend;  .\gradlew.bat test      # JUnit + Testcontainers (starts its own Postgres in Docker)
cd frontend; npm test                # Vitest
cd frontend; npm run lint; npm run format:check
```

## Stop

```powershell
docker compose down        # keeps the data; "docker compose down -v" deletes it
```
