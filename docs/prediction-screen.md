# Prediction screen

Where players enter their score predictions; the main page after login. Rules: [game-rules.md](game-rules.md). Ported from ScoreCall's `predictionEntry` component; the prediction-entry story builds it.

## What the player sees

- The **next open gameweek** by default: the earliest gameweek whose deadline hasn't passed. If every gameweek is past (end of the season), the last one.
- ◀ ▶ arrows to move to the previous and next gameweek.
- The **deadline** in local time, and a live countdown.
- One row per match: kickoff, home team, two score fields, away team. Fields are pre-filled with the player's saved prediction.
- **Save predictions** sends only the rows changed since the last save. Both fields empty means "no prediction" and is skipped.
- After the deadline the gameweek is **read-only** (a lock message replaces the countdown). Once a match is played, the result and the points are shown: `+8` for an exact score, `+3` for the right outcome, `+0`, or `Void` for a postponed match.
- A **postponed** match can't be predicted (it will come back in a later gameweek).
- If a crest image is missing, the row still shows the team name.

## How it's planned

```
React page  PredictPage
  ├─ GET  /api/gameweeks/current           → next open gameweek (or the last one)
  ├─ GET  /api/gameweeks/{id}              → fixtures + the signed-in player's predictions
  └─ PUT  /api/gameweeks/{id}/predictions  → save changed rows; then reload the gameweek
        └─ PredictionController → PredictionService (@Transactional)
```

- **The deadline is enforced in the backend.** The page only disables the fields; the save endpoint rejects any save at or after the deadline, or once the gameweek is locked, whatever the browser sends (HTTP 409 with a message).
- **Own predictions only:** the user comes from the Spring Security session, never from the request body or URL.
- **Goals:** 0 to 20, checked in the browser and again with Bean Validation (`@Min`/`@Max`) on the request DTO, and by a `CHECK` constraint.
- **Messages:** success and error messages are shown inline on the page (no platform toast to rely on).
- **Crests** load from `https://crests.football-data.org` (`team.crest_url`).
