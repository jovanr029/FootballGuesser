# 003: Fixture and result data source

- **Status:** Accepted (carried over from ScoreCall decision 002, accepted by the PO on 2026-10-11 after spike ScoreCall#5)
- **Date:** 2026-10-11, ported 2026-12-14

## Decision

Use the **football-data.org API v4, free plan**, as the source for teams, fixtures, results and the league table. The backend calls it with the header `X-Auth-Token: <key>`. The key comes from the environment variable `FOOTBALL_DATA_API_KEY` (locally from the gitignored `.env`, in production from the host's secrets) and is never stored in git or logged.

Fallback (not needed for now): the admin enters fixtures and results by hand.

## What was tested (in the ScoreCall spike)

Real calls with a free API key on 2026-10-11:

| Call                                                     | Result                                                                             |
| -------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| `GET /v4/competitions/PL/matches`                        | 200 · 380 matches for 2026/27 (58 finished, 1 in play, 321 timed), 10 per matchday |
| `GET /v4/competitions/PL/standings`                      | 200 · one `TOTAL` table with 20 rows                                               |
| `GET /v4/competitions/PL/teams`                          | 200 · 20 teams                                                                     |
| `GET /v4/competitions/PL/matches?season=2025` and `2024` | 200 · used to find rescheduled matches (see below)                                 |

- **Free plan:** the Premier League is one of 12 free competitions ("free. Forever.").
- **Rate limit:** 10 requests per minute. The response header `x-requests-available-minute` shows what is left.
- **Live status works:** a match was `IN_PLAY` during the test. Free-plan scores can be delayed; that's fine, because only `FINISHED` matches are scored.

## Key finding: rescheduled matches keep their original matchday

The API's `matchday` is the **original** Premier League matchday, even when the match is played weeks earlier or later. From past seasons:

| Season  | Match                      | API matchday | Actually played                                                |
| ------- | -------------------------- | ------------ | -------------------------------------------------------------- |
| 2024/25 | Everton v Liverpool        | 15           | 12 Feb 2025, during matchday 25 (+66 days, storm postponement) |
| 2024/25 | Aston Villa v Liverpool    | 29           | During matchday 26 (−24 days, brought forward)                 |
| 2024/25 | Newcastle v Crystal Palace | 29           | During matchday 32 (+32 days)                                  |
| 2025/26 | Wolves v Arsenal           | 31           | During matchday 27 (−31 days)                                  |
| 2025/26 | Man City v Crystal Palace  | 31           | During matchday 36 (+53 days)                                  |

So 2–3 matches per season move, **in both directions**. Once played, they show as `FINISHED` like any other match; the `POSTPONED` status is only visible while no new date is set.

**Consequence for the sync:** assign each fixture to a gameweek **by its kickoff date**, never by the API matchday (the rule Fantasy Premier League uses):

1. Build each gameweek's deadline from its "regular" fixtures: the matches played within a few days of the rest of their API matchday.
2. Every fixture belongs to the **latest gameweek whose deadline is before its kickoff**.
3. When a fixture's gameweek changes (postponed, or moved forward or back), predictions made for it in the old gameweek are **voided** (0 points); players predict it again in the new gameweek. This is the PO rule from [game-rules.md](../game-rules.md), applied to both directions.

## Mapping to our data model

Tables and columns are planned in [data-model.md](../data-model.md).

| API                                                        | Database                                                                    |
| ---------------------------------------------------------- | --------------------------------------------------------------------------- |
| `season.id` (e.g. 2502)                                    | `season.external_id`                                                        |
| `season.startDate` / `endDate`                             | `season.start_date` / `end_date`; name built as `2026/27`                   |
| `team.id` / `shortName` / `tla` / `crest`                  | `team.external_id` / `name` / `short_name` / `crest_url`                    |
| `match.id`                                                 | `fixture.external_id`                                                       |
| `match.utcDate`                                            | `fixture.kickoff` (`timestamptz`, UTC)                                      |
| `match.score.fullTime.home` / `.away`                      | `fixture.home_goals` / `away_goals`                                         |
| `match.matchday`                                           | Not used as the gameweek (see above); only used to find "regular" fixtures  |
| standings `TOTAL` row: `position`, `playedGames`, `points` | `season_team.position`, `played`, `points`                                  |

### Status mapping

| API status                            | `fixture.status` |
| ------------------------------------- | ---------------- |
| `SCHEDULED`, `TIMED`                  | `SCHEDULED`      |
| `IN_PLAY`, `PAUSED`                   | `LIVE`           |
| `FINISHED`, `AWARDED`                 | `FINISHED`       |
| `POSTPONED`, `SUSPENDED`, `CANCELLED` | `POSTPONED`      |

## Call budget

A full sync is 2 calls (matches + standings); teams only change once a season. Every 30 minutes is far below 10 calls per minute.

## Sample (trimmed) responses

Match:

```json
{
  "id": 560542,
  "utcDate": "2026-08-21T19:00:00Z",
  "status": "FINISHED",
  "matchday": 1,
  "lastUpdated": "2026-10-11T00:20:32Z",
  "homeTeam": { "id": 57, "shortName": "Arsenal", "tla": "ARS" },
  "awayTeam": { "tla": "COV" },
  "score": {
    "winner": "HOME_TEAM",
    "duration": "REGULAR",
    "fullTime": { "home": 3, "away": 0 },
    "halfTime": { "home": 2, "away": 0 }
  }
}
```

Team:

```json
{
  "id": 57,
  "name": "Arsenal FC",
  "shortName": "Arsenal",
  "tla": "ARS",
  "crest": "https://crests.football-data.org/57.png"
}
```

Standings row: `{ "position": 1, "team": { "tla": "MCI" }, "playedGames": 6, "points": 18 }`

## Open points

- **Terms of use:** before go-live, the PO confirms on football-data.org that a private, non-commercial app for friends is fine, and whether attribution is expected (if so, add "Data: football-data.org" to the footer).
- **Crests** are images from `https://crests.football-data.org`. If the frontend gets a Content Security Policy, allow `img-src` for that domain.
