# Fixture sync

Keeps the current Premier League season up to date from football-data.org: teams, gameweeks, fixtures, results and the league table. Source and decisions: [decisions/003-fixture-source.md](decisions/003-fixture-source.md). This is the planned design, ported from ScoreCall; the fixture-sync story builds it.

## How it runs

```
GitHub Actions workflow (cron, every 30 minutes)
  └─ POST /api/admin/sync        header with a shared secret (SYNC_TOKEN), not a user session
       └─ FixtureSyncService     @Transactional: all or nothing; writes a sync_log row
            ├─ FootballDataClient   2 calls: /matches, /standings (Spring RestClient, X-Auth-Token)
            ├─ GameweekAssigner     fixture → gameweek by kickoff date (pure logic, unit-tested)
            └─ writes, in one transaction:
                 lock passed gameweeks → season → teams → gameweeks → fixtures → table → lock again
                 for each changed fixture:
                   ├─ PredictionStatusService   void / re-open predictions when a fixture is postponed or changes gameweek
                   └─ ScoringService            score predictions when a fixture finishes; re-score a corrected result
```

- **Why GitHub Actions and not `@Scheduled`:** the free Render service sleeps after ~15 minutes without traffic, so an in-app scheduler would not fire. The workflow's request also wakes the service. Locally (and if the backend ever runs on an always-on host), a `@Scheduled` job can call the same service. See [decisions/002-hosting.md](decisions/002-hosting.md).
- **The endpoint is protected** by a secret token (GitHub secret + backend environment variable), compared in constant time. It never takes parameters that change what is synced.
- **Calls before writes:** both API calls happen before the transaction starts, so a slow API never holds a database connection. (In ScoreCall this was a Salesforce rule, callouts before DML; here it's simply good practice.)
- **Only changes are written.** Compare with what is stored and skip unchanged rows; a run with nothing new writes nothing.
- **All or nothing:** any error rolls back the whole run, and a failed sync_log row is written in a separate transaction (`REQUIRES_NEW`) so the error is kept.
- **No triggers:** ScoreCall reacted to fixture changes in an Apex trigger. Here the sync service calls `PredictionStatusService` and `ScoringService` directly for the fixtures it changed, so the flow is visible in one place.
- **Gameweeks** are assigned by kickoff date (the API's matchday stays the original one for rescheduled matches).
- **Locking:** gameweeks whose deadline has passed are locked _before_ fixture changes are applied, so a last-minute postponement can't re-open them (`gameweek.locked`, see [game-rules.md](game-rules.md)).
- **Season table prediction deadline:** filled only when empty and the season hasn't started. When launching mid-season, the PO sets it by hand.
- **Rate limit:** 10 calls per minute on the free plan; a run uses 2.

## Sync logs

An admin-only page shows one row per run that **failed** or **changed something**: status, start/finish time, a summary and, for failures, the error. A failed run wrote nothing. Logs older than 14 days are deleted by the sync.

## Setting it up

Planned (details in the fixture-sync and deploy stories):

1. Put `FOOTBALL_DATA_API_KEY` in the local `.env` and in the backend host's secrets.
2. Generate a random `SYNC_TOKEN`; set it in the backend host and as a GitHub Actions secret.
3. Run the sync once by hand (`workflow_dispatch` or a local call) to load the whole season, then check the sync logs.
4. Enable the scheduled workflow. To stop it (e.g. after the last match of the season), disable the workflow in GitHub → Actions.
