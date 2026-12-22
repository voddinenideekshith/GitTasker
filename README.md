# GitTasker

A task-management web app: sign in with GitHub, manage your own tasks through a
server-rendered UI or a JSON API. Tasks are stored in MongoDB and scoped to the
signed-in GitHub user.

## Stack (actual)

- Java 21, Spring Boot 3.5, Thymeleaf UI
- Spring Security with GitHub OAuth2 login
- MongoDB (Spring Data MongoDB) - the only datastore
- In-memory cache; Actuator health endpoint at `/actuator/health`
- IPFS: **stub only** - `IpfsService` currently returns a mock CID and does not
  talk to a real IPFS node yet. Wiring a pinning service is future work.

There is no PostgreSQL or Redis in the current application.

## Run locally

Prerequisites: JDK 21, Maven, MongoDB (or `docker compose up -d` for a local one),
and a GitHub OAuth app for login.

```bash
cd generated-spring
export SPRING_DATA_MONGODB_URI=mongodb://localhost:27017/GitTasker
export SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_ID=<your-client-id>
export SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_SECRET=<your-client-secret>
mvn spring-boot:run
```

Open http://localhost:8080 - you will be redirected to GitHub to sign in.
The OAuth app callback URL must be `http://localhost:8080/login/oauth2/code/github`
(locally) or `https://<your-domain>/login/oauth2/code/github` in production.

## Tests

```bash
cd generated-spring
mvn test
```

Unit tests (Mockito) cover the service, controller, repository and comment layers,
including owner-isolation checks.

## Endpoints

- Web UI: `/` (landing), `/login`, `/tasks`, `/tasks/new`, `/tasks/edit/{id}`
- JSON API (authenticated, owner-scoped): `GET|POST /tasks/api`,
  `PUT|DELETE /tasks/api/{id}`, `GET /tasks/api/ipfs/{cid}`,
  `GET|POST /api/comments...`
- Health: `GET /actuator/health`

## Deployment

The repo ships a multi-stage `Dockerfile` and a `render.yaml` Blueprint
(Render/Railway-style Docker host + MongoDB Atlas is the recommended low-cost
setup). Required environment variables on the host:

- `SPRING_DATA_MONGODB_URI`
- `SPRING_DATA_MONGODB_DATABASE` (default `GitTasker`)
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_ID`
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_SECRET`
- `PORT` (provided by most hosts; defaults to 8080)

See `.env.example`. Never commit real credentials. Note: credentials were
previously committed to this repository's history and must be rotated before
any public launch (see `SECURITY_ROTATION_REQUIRED.md`).
