# ProductPilot

Turn customer feedback into the right features to build.

ProductPilot is a workspace for an early-stage team: a public feedback widget, a shared inbox, support tickets, similarity suggestions, a scored opportunity list, a roadmap, an editable PRD, and an approval step before a GitHub issue is created.

**[Read the case study →](https://david-preziuso.github.io/case-studies/productpilot/)**

![Opportunities ranked by a transparent priority score](docs/screenshots/portfolio/06-opportunities.png)

**Highlights**

- **Customer quotes are evidence.** A supporting quote must appear in the original note, and quotes stay attached from the inbox through the PRD.
- **AI suggests, people decide.** Similar feedback is grouped only after someone confirms it, and a GitHub issue is created only after explicit approval.
- **A score you can audit.** Priority weights are editable, and a blank input is left out and the remaining weights renormalized instead of being counted as zero.
- **Works without keys.** Without an OpenAI key, a deterministic classifier takes over and the UI labels its output as simulated.

**Stack:** Angular · Java 21 / Spring Boot · PostgreSQL + pgvector · Flyway · OpenAI (optional) · GitHub API

## What runs without API keys

With `OPENAI_API_KEY` and GitHub credentials empty, the app stays fully usable:

- Feedback is classified by a deterministic keyword adapter. Quotes that are not in the original text are dropped.
- Similar feedback uses a local 128-dimension hash stored in pgvector. Suggestions are never merged on their own.
- The AI workspace answers from stored records and labels itself as grounded, not as a live model call.
- Approved GitHub issues are stored with a simulated URL.
- Inbound email is a signed local simulator. It does not send or receive real mail.

The Northstar Analytics workspace is seeded on first startup: 50 feedback submissions, 20 customers, 12 support tickets, recurring themes, 8 opportunities (one in each roadmap column, including Shipped and Declined), and sample PRDs. Sign in as `demo@productpilot.dev` / `Demo1234!`.

A demo banner stays visible in that workspace so simulated output is not mistaken for a live provider.

## Local setup

Requirements: Java 21, Maven 3.9, Node 20, and Docker.

Check that `mvn -version` reports Java 21. If it doesn't, point `JAVA_HOME` at a JDK 21 installation.

Start PostgreSQL with pgvector. It is published on host port 5433, so it won't clash with a local Postgres on 5432.

```bash
docker compose up -d postgres
```

Backend, from the repository root:

```bash
cd backend
mvn spring-boot:run
```

The API listens on http://localhost:8088. Flyway applies the schema, then the demo workspace is seeded if `demo@productpilot.dev` does not exist yet.

Frontend, in another terminal:

```bash
cd frontend
npm install
npx ng serve
```

Open http://localhost:4200. The dev server proxies `/api` and `/widget.js` to port 8088.

Sample customer site with the widget embedded: http://localhost:4200/try/northstar.

## Tests

```bash
cd backend && mvn test
cd frontend && npx ng test --watch=false --browsers=ChromeHeadless
```

Backend integration tests use `jdbc:postgresql://localhost:5433/productpilot_test`. Create it once:

```bash
docker exec productpilot-postgres-1 psql -U productpilot -d postgres -c "CREATE DATABASE productpilot_test OWNER productpilot;"
```

## Docker Compose

```bash
docker compose up --build
```

The UI is published on http://localhost:4200 and the API on http://localhost:8088. Inside Compose the backend listens on 8080; the published host port is 8088.

Copy `.env.example` to `.env` before putting real secrets there. Do not commit `.env`.

## Live providers

Set the variables in `.env.example` only when you want a real provider:

- `OPENAI_API_KEY` switches classification and embeddings to OpenAI. Customer text is fenced as untrusted input. The conversational workspace still answers from retrieved records and says so.
- `GITHUB_TOKEN` plus `GITHUB_REPO` (`owner/name`), or the OAuth client id and secret, creates a real issue only after a person checks the approval box on an approved PRD.
- `EMAIL_WEBHOOK_SECRET` verifies `X-ProductPilot-Signature` (HMAC-SHA256 of the raw body) on `POST /api/public/email/inbound`. DNS, a provider, and a verified webhook are still required before any real mailbox works. The Settings page simulator is the supported local path.

## Widget

```html
<script src="http://localhost:8088/widget.js" data-project-id="PUBLIC_PROJECT_ID" data-api="http://localhost:8088"></script>
```

Settings prints the snippet for the signed-in workspace. The script does not contain private credentials. Submissions are rate limited, size limited, validated, and checked against the project's allowed domains when the browser sends an `Origin`.

## Further reading

- [Architecture](docs/architecture.md)
- [HTTP API](docs/api.md)
