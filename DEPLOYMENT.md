# GitTasker deployment readiness — gittasker.gritgrid.in

Status: documentation only. No DNS, OAuth app, hosting account, or production
setting has been changed. Merge and deployment require the owner's separate
explicit approval.

## Architecture being shipped

Spring Boot 3 / Java 21 + Thymeleaf (in `generated-spring/`), GitHub OAuth2
login, MongoDB (the datastore the code actually uses), IPFS for task JSON via
a Kubo-compatible HTTP API. PostgreSQL/Redis are **not** in the current stack;
adding them is a separate migration project, not a launch fix. Cache is
in-memory (`spring.cache.type=simple`).

## Hosting options (owner chooses; nothing signed up)

| Option | Fit | Notes |
| --- | --- | --- |
| Render (Docker web service) | Recommended first launch | `render.yaml` in repo root; free/low tier; health check `/actuator/health` |
| Railway (Docker) | Good alternative | Simple env-var management; usage-based billing |
| Azure Container Apps + ACR | Existing `azure.yaml`/workflows | More cost/complexity; deploy workflows must be made manual-only first (see below) |

Database: MongoDB Atlas free tier. IPFS: a pinning service with a
Kubo-compatible API, or a self-hosted Kubo node. Without `IPFS_API_URL` the
app runs in explicit stub mode (mock CIDs) — **not acceptable for launch**.
Production must set `IPFS_REQUIRED=true`: startup then fails fast when
`IPFS_API_URL` is missing instead of issuing mock CIDs, and
`/actuator/health/readiness` reports DOWN if required IPFS is unavailable.
`render.yaml` already sets `IPFS_REQUIRED=true`.

## Required environment variables (names only)

- `SPRING_DATA_MONGODB_URI`, `SPRING_DATA_MONGODB_DATABASE`
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_ID`
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_SECRET`
- `IPFS_API_URL`, `IPFS_API_KEY`, `IPFS_GATEWAY_URL`, `IPFS_REQUIRED=true`
- `SESSION_COOKIE_SECURE=true` (behind HTTPS), `SPRING_THYMELEAF_CACHE=true`
- `PORT` (set by the host)

## Owner-only steps before launch

1. **Rotate compromised credentials.** MongoDB password and GitHub OAuth
   client secret were previously committed to this public repo's history.
   Rotate both; never reuse the exposed values. See
   `SECURITY_ROTATION_REQUIRED.md`.
2. **GitHub OAuth app:** register callback URL
   `https://gittasker.gritgrid.in/login/oauth2/code/github` (and a localhost
   callback for development). Owner creates/changes the OAuth app.
3. **DNS:** point `gittasker.gritgrid.in` at the chosen host per its custom
   domain instructions; enable HTTPS. Owner changes DNS.
4. **Workflow permission (P0, blocks safe merge):** the Muse GitHub App
   cannot edit `.github/workflows/*` (403). Either grant it the `workflows`
   permission (repo Settings -> GitHub Apps / installation permissions) or
   apply these exact manual edits on GitHub:
   - `deploy.yml` and `acr-build-and-deploy.yml`: delete the
     `on: push: branches: [main]` trigger so only `on: workflow_dispatch:`
     remains — merging to `main` must never auto-deploy to Azure.
   - `ci.yml`: JDK 17 -> 21 (pom targets Java 21; this is the failing CI
     check).
   - Delete duplicate `maven-test.yml`.
   Corrected copies of the three kept workflows are already committed
   locally on the launch branch; they just cannot be pushed by the App.
5. **Remaining junk:** the bundled Windows JDK tree and other tracked junk
   listed in the launch patch can be removed in one local commit:
   `git rm -r java-1.8.0-openjdk-1.8.0.392-1.b08.redhat.windows.x86_64` plus
   the root scripts named in the PR. (Per-file API deletion needs hundreds of
   approval cards, so this is left as one manual commit.)
6. Set the environment variables above in the host's secret store; verify
   `/actuator/health` returns UP and GitHub login round-trips on the domain.

## Merge order

PR #1 (UI) into `main`, then PR #2 (launch readiness, stacked on #1),
after ChatGPT independent review and owner merge approval. CI must be green
on the merged head; until workflow step 4 is done, one duplicate CI check
will keep failing on JDK 17.

## Security notes (review-fix branch)

- **CSRF:** all cookie-authenticated writes, including `/tasks/api/**` and
  `/api/comments`, require a CSRF token. Browser forms include it
  automatically; JavaScript/API clients must read the `XSRF-TOKEN` cookie
  and send it as the `X-XSRF-TOKEN` header (see `gtFetch()` in
  `static/js/gittasker.js`).
- **Comments** are owner-scoped through their task: listing or adding
  comments on a missing or other-owned task returns 404.
- **Owner identity:** tasks are keyed by the immutable GitHub numeric id
  (`github:<id>`), not the mutable login. Legacy login-keyed rows still
  match on read and are rewritten to the stable key on update; the login is
  kept only as a display field (`ownerLogin`).
