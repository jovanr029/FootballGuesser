# 002: Hosting at $0 per month

- **Status:** Accepted by the PO on 2026-12-13/14 as the plan. **Free-tier terms are not verified yet:** check them again before the first deploy.
- **Date:** 2026-12-14

## Decision

| Piece            | Where                                     | Notes                                                                                                                                                         |
| ---------------- | ----------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Frontend (React) | **Cloudflare Pages** or **Vercel**, free   | Static files from `npm run build`. Pick one at the deploy story                                                                                              |
| Backend          | **Render** free web service, Docker image  | Sleeps after ~15 min without traffic; the first request after that takes a while (cold start)                                                                 |
| Database         | **Neon** free Postgres                     | Use the same Postgres major version locally (`docker-compose.yml`) and in Neon                                                                               |
| Fixture sync     | **GitHub Actions cron**, every 30 minutes  | Render's free tier sleeps, so an in-app scheduler can't be trusted. The workflow calls a protected backend endpoint, which also wakes the service. See [fixture-sync.md](../fixture-sync.md) |
| Backups          | **GitHub Actions**, nightly `pg_dump`      | Stored as a workflow artifact or in a private location; retention to be decided at the deploy story                                                           |
| Secrets          | Render / Neon / GitHub Actions secrets     | Never in git                                                                                                                                                  |

## Open points (check before the first deploy)

- Current free-tier limits and terms of Render, Neon, Cloudflare Pages / Vercel and GitHub Actions (sleep time, hours per month, storage, inactivity suspension).
- Postgres version supported by Neon; align `docker-compose.yml` and the Testcontainers image.
- GitHub Actions scheduled workflows can be delayed at busy times and are disabled after 60 days without repository activity in public repos.
- Frontend and backend on different domains: session cookie settings (`SameSite`, `Secure`) and CORS, or a proxy/rewrite on the frontend host so the browser sees one origin.
- football-data.org terms for a private, non-commercial app, and whether attribution is expected (open since ScoreCall).
