# Data model

The planned PostgreSQL schema, ported from ScoreCall's Salesforce objects. See [game-rules.md](game-rules.md) for the rules it supports. Nothing here exists yet: the tables are created by Flyway migrations in the data-model story, and details may change there.

Conventions: `snake_case` table and column names; `id bigint generated always as identity` primary keys; foreign keys as `<table>_id`; times as `timestamptz` (stored in UTC); `created_at` / `updated_at` on player data. Enums are stored as `text` with a `CHECK` constraint and mapped with `@Enumerated(EnumType.STRING)`.

```mermaid
erDiagram
    season ||--o{ gameweek : has
    season ||--o{ season_team : has
    team ||--o{ season_team : "plays in"
    gameweek ||--o{ fixture : contains
    team ||--o{ fixture : "home / away"
    fixture ||--o{ prediction : "predicted in"
    gameweek ||--o{ prediction : "predicted in"
    app_user ||--o{ prediction : makes
    season ||--o{ table_prediction : for
    team ||--o{ table_prediction : places
    app_user ||--o{ table_prediction : makes
    league ||--o{ league_member : has
    app_user ||--o{ league_member : joins
```

## Users

### app_user

Replaces the Salesforce `User` (and ScoreCall's site sign-up). `user` is a reserved word in Postgres, hence `app_user`.

| Column        | Type                  | Notes                                       |
| ------------- | --------------------- | ------------------------------------------- |
| id            | bigint, PK            |                                             |
| email         | text, unique (lower)  | Login name; unique ignoring case            |
| display_name  | text                  | Shown on the leaderboard                    |
| password_hash | text                  | BCrypt, never the password                  |
| role          | text                  | `PLAYER` / `ADMIN`                          |
| created_at    | timestamptz           |                                             |

## Reference data

Filled by the fixture sync (or by the admin as a fallback). Readable by every signed-in player.

### season

| Column                     | Type                  | Notes                                                       |
| -------------------------- | --------------------- | ----------------------------------------------------------- |
| name                       | text                  | `2026/27`                                                   |
| status                     | text                  | `UPCOMING` / `ACTIVE` / `FINISHED`                          |
| start_date, end_date       | date                  |                                                             |
| table_prediction_deadline  | timestamptz           | Normally first kickoff − 1 h; set by hand when launching mid-season |
| external_id                | int, unique           | API season ID                                               |

### team

| Column      | Type         | Notes                  |
| ----------- | ------------ | ---------------------- |
| name        | text         | Arsenal                |
| short_name  | varchar(3)   | ARS                    |
| crest_url   | text         | Badge image for the UI |
| external_id | int, unique  | API team ID            |

Teams aren't tied to a season, so a club can be relegated and come back.

### season_team

Which 20 teams play in a season, and the league table.

| Column          | Type        | Notes                                                         |
| --------------- | ----------- | ------------------------------------------------------------- |
| season_id       | FK → season |                                                               |
| team_id         | FK → team   |                                                               |
| position        | int         | Live position; the final position once the season is finished |
| points, played | int         | For displaying the table                                      |

Unique `(season_id, team_id)`. (ScoreCall needed a `Unique_Key__c` text field filled by a trigger; Postgres has composite unique constraints.)

### gameweek

| Column    | Type        | Notes                                                                                     |
| --------- | ----------- | ----------------------------------------------------------------------------------------- |
| season_id | FK → season |                                                                                           |
| number    | int         | 1–38. Unique `(season_id, number)`                                                        |
| locked    | boolean     | Sticky lock set by the sync once the deadline has passed. Never set back to false (see below) |

**First kickoff and deadline are calculated, not stored** (ScoreCall used a roll-up summary plus a formula field): `first_kickoff = min(fixture.kickoff) where status <> 'POSTPONED'`, `deadline = first_kickoff − 1 hour`. Planned as a query in the repository (or a database view). A gameweek is locked when `locked` is true **or** the deadline has passed.

### fixture

| Column                    | Type          | Notes                                                    |
| ------------------------- | ------------- | -------------------------------------------------------- |
| gameweek_id               | FK → gameweek | Changes when a postponed match is rescheduled            |
| home_team_id, away_team_id | FK → team    | `CHECK (home_team_id <> away_team_id)`                   |
| kickoff                   | timestamptz   |                                                          |
| status                    | text          | `SCHEDULED` / `LIVE` / `FINISHED` / `POSTPONED`          |
| home_goals, away_goals    | int, nullable | Final score. `CHECK`: a `FINISHED` match has both        |
| external_id               | int, unique   | API match ID                                             |

**Sync note:** in the Premier League a rescheduled match usually keeps its original matchday number in the API. The sync must assign it to a gameweek by its **new kickoff date**, not by the API matchday ([decisions/003-fixture-source.md](decisions/003-fixture-source.md)).

## Player data

Salesforce protected predictions with a Private org-wide default and record ownership. Here there is no automatic sharing: **every query in the service layer filters by the signed-in user**, and other players' predictions are returned only by a dedicated endpoint that checks the deadline first. Tests must prove both.

### prediction

| Column                 | Type          | Notes                                                                     |
| ---------------------- | ------------- | ------------------------------------------------------------------------- |
| user_id                | FK → app_user | The player                                                                |
| fixture_id             | FK → fixture  |                                                                           |
| gameweek_id            | FK → gameweek | Gameweek it was predicted in; does **not** follow the fixture if it moves |
| home_goals, away_goals | int           | Predicted score. `CHECK` 0–20                                             |
| status                 | text          | `OPEN` / `SCORED` / `VOIDED`                                              |
| points                 | int           | 0, 3 or 8                                                                 |
| exact_score            | boolean       | Used for the tie-breaker                                                  |
| created_at, updated_at | timestamptz   |                                                                           |

Unique `(user_id, fixture_id, gameweek_id)`.

**Postponement:** when a fixture is postponed, its predictions become `VOIDED` with 0 points. When it's rescheduled into a later gameweek, players predict it again. The new prediction has a different `gameweek_id`, so the unique constraint allows it.

### table_prediction

20 rows per player per season.

| Column             | Type          | Notes                     |
| ------------------ | ------------- | ------------------------- |
| user_id            | FK → app_user | The player                |
| season_id, team_id | FK            |                           |
| predicted_position | int           | `CHECK` 1–20              |
| points             | int, nullable | 20 / 15 / 10 / 5 / 0      |

Unique `(user_id, season_id, team_id)` (each team once) and unique `(user_id, season_id, predicted_position)` (each position once). Saving a reordered table swaps positions, so either save all 20 rows by delete-and-insert in one transaction, or make the position constraint `DEFERRABLE INITIALLY DEFERRED`.

## Leagues

### league

| Column      | Type          | Notes                     |
| ----------- | ------------- | ------------------------- |
| name        | text          |                           |
| description | text          |                           |
| owner_id    | FK → app_user | The league's commissioner |

Leagues continue across seasons; standings are per season.

### league_member

| Column      | Type          | Notes                          |
| ----------- | ------------- | ------------------------------ |
| league_id   | FK → league   |                                |
| user_id     | FK → app_user | `NOT NULL`                     |
| joined_date | date          |                                |

Unique `(league_id, user_id)`.

## Operations

### sync_log

One row per fixture-sync run that **failed** or **changed something**: status, started/finished time, a summary ("Fixtures changed: 3, gameweeks locked: 1, …") and, for failures, the error. Rows older than 14 days are deleted by the sync itself. See [fixture-sync.md](fixture-sync.md).

## Configuration (not in the database)

| ScoreCall                                    | FootballGuesser                                                                                      |
| -------------------------------------------- | ---------------------------------------------------------------------------------------------------- |
| `Scoring_Rule__mdt` (custom metadata)        | `footballguesser.scoring.*` in `application.yml` → `@ConfigurationProperties` record. Versioned in git |
| `ScoreCall_Settings__c.Invite_Code__c`       | Environment variable (e.g. `INVITE_CODE`); empty = sign-up closed. Not case-sensitive                 |
| `Username_Suffix__c`, account/profile Ids    | Not needed: own user table                                                                           |
| `Friend_Signup__e` + permission set trigger  | Not needed: sign-up creates the `app_user` row with role `PLAYER` directly                           |

## Leaderboards

Leaderboards aren't stored. They're calculated on demand: the sum of each player's `prediction.points` and `table_prediction.points` for the season, plus the count of exact scores, in one SQL aggregate query, with the rank from `RANK() OVER (ORDER BY points DESC, exact_scores DESC)`. `RANK()` gives exactly the shared-place rule (1, 2, 2, 4). The data volume is tiny (a handful of players × 380 matches), and there are no stored totals to keep in sync.

## Rules the database enforces

ScoreCall used validation rules; here they become `CHECK` constraints (plus Bean Validation on the request DTOs, so the API returns a clear 400 before the database is reached).

| Table            | Rule                                | ScoreCall equivalent       |
| ---------------- | ----------------------------------- | -------------------------- |
| fixture          | Home and away team differ           | `Teams_Must_Differ`        |
| fixture          | `FINISHED` requires both goals      | `Finished_Requires_Score`  |
| prediction       | Goals between 0 and 20              | `Goals_Not_Negative`       |
| table_prediction | Position between 1 and 20           | `Position_In_Range`        |
| league_member    | `user_id NOT NULL`                  | `User_Required`            |
| gameweek         | Locked stays locked                 | `Locked_Stays_Locked`      |

"Locked stays locked" compares the old and new value, which a `CHECK` can't do. The service never unlocks; optionally a small `BEFORE UPDATE` trigger makes it a database guarantee. Decide in the data-model story.

## Access

| Role     | Access                                                                                           |
| -------- | ------------------------------------------------------------------------------------------------ |
| `ADMIN`  | Everything a player can do, plus sync logs, manual sync/rescore, season settings                 |
| `PLAYER` | Read reference data and leaderboards; create/edit **own** predictions and table prediction before the deadline; read others' after it |
| Anonymous | Health check, sign-up (with invite code), login                                                 |

Enforced by Spring Security (URL rules and/or `@PreAuthorize`) plus the per-user filtering in the services.
