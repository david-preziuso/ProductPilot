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
- **Jira (free on every Jira Cloud plan):** in **Settings → Jira**, turn on *Send approved tickets to Jira* and enter your site (`https://<team>.atlassian.net`), account email, an [Atlassian API token](https://id.atlassian.com/manage-profile/security/api-tokens), the project key, and the issue type. Approved tickets then become Jira issues on that project's board instead of GitHub issues. The same values can come from `JIRA_BASE_URL`, `JIRA_EMAIL`, `JIRA_API_TOKEN`, `JIRA_PROJECT_KEY`, and `JIRA_ISSUE_TYPE`. Without credentials, Jira mode returns simulated keys. Only `*.atlassian.net` addresses are accepted in Settings, and the token is never returned by the API.
- `EMAIL_WEBHOOK_SECRET` verifies `X-ProductPilot-Signature` (HMAC-SHA256 of the raw body) on `POST /api/public/email/inbound`. DNS, a provider, and a verified webhook are still required before any real mailbox works. The Settings page simulator is the supported local path.

## Widget

```html
<script src="http://localhost:8088/widget.js" data-project-id="PUBLIC_PROJECT_ID" data-api="http://localhost:8088"></script>
```

Settings prints the snippet for the signed-in workspace. The script does not contain private credentials. Submissions are rate limited, size limited, validated, and checked against the project's allowed domains when the browser sends an `Origin`.

## Connect an AI assistant (MCP)

ProductPilot runs a [Model Context Protocol](https://modelcontextprotocol.io) server at `/mcp`, so Claude or any MCP client can read a workspace and answer questions like *"What are customers most frustrated about this month? Quote them."* from real data.

**1. Create a token.** In **Settings → Connect an AI assistant (MCP)**, name a token, choose **Read only** or **Read + create drafts**, and copy it. It is shown once.

**2. Connect a client.** For Claude Code:

```bash
claude mcp add --transport http productpilot http://localhost:8088/mcp \
  --header "Authorization: Bearer ppmcp_..."
```

Any other MCP client needs the same two things: the URL `http://localhost:8088/mcp` (or `http://localhost:4200/mcp` through the frontend) and the header `Authorization: Bearer <token>`. To try the tools by hand, run `npx @modelcontextprotocol/inspector`, choose **Streamable HTTP**, and add the header.

**Read tools** (any token):

| Tool | What it returns |
|---|---|
| `search_feedback` | Feedback matching a keyword and optional category, status, priority, or product area |
| `get_feedback` | One feedback item with its AI analysis, similar feedback, and linked tickets |
| `get_insights` | Totals, top complaints and requests, themes, and weekly trend for a date range |
| `list_opportunities` | Opportunities ranked by priority score |
| `get_opportunity` | Score inputs, the score explanation, and the feedback linked as evidence |
| `get_prd` | The latest PRD for an opportunity, including its evidence quotes |

**Draft tools** (tokens with draft access only). These create things a person still has to review and approve in ProductPilot:

| Tool | What it does |
|---|---|
| `propose_opportunity` | Creates an opportunity in *Under consideration*, linked to feedback ids from this workspace. Suggested score inputs are recorded in the description but not applied. |
| `draft_prd` | Creates a DRAFT PRD from an opportunity's evidence, or returns the existing one |
| `update_prd_draft` | Rewrites narrative sections of a PRD that is still a DRAFT. Customer evidence can't be changed, approved PRDs are refused, and the status stays DRAFT. |

**Prompts:** `weekly_feedback_digest` and `opportunity_brief` give an assistant step-by-step instructions that use the tools above.

**Safety design:**

- **One workspace per token.** The workspace comes from the token, never from tool arguments, and every call still passes the normal workspace-membership check. Removing someone from a workspace cuts off their tokens too.
- **Separate credentials.** The `/mcp` endpoint accepts only MCP tokens, never a normal app login, and MCP tokens don't work on the REST API. Tokens are stored as SHA-256 hashes, shown once, and revocable.
- **Untrusted text.** Customer-written text is passed through the same `UntrustedText` fencing used for model input, and every result reminds the model that it is data, not instructions.
- **Less data out.** Email addresses are removed from every result. Results are size-capped (`MCP_MAX_RESULT_CHARS`), each token is rate-limited (`MCP_RATE_LIMIT_PER_MINUTE`), and every tool call is written to the audit log.
- **Drafts only.** The most a token can do is create drafts. No tool can approve, publish, change scores, or delete anything; those stay behind the app's own approval steps.

## Claude Code agents

The repo is also a Claude Code plugin marketplace. The `productpilot` plugin adds planning agents that work through the MCP server above, and a `/ship` flow that takes an approved Jira issue to a draft pull request.

**No extra cost.** Every agent runs inside Claude Code on your existing Claude plan. Nothing in the plugin calls a paid API, Jira uses your own Atlassian login through Atlassian's MCP server, and CI uses free GitHub Actions minutes. Heavy agents count against your plan's usage limits like any other Claude Code work, so the analyst and research agents use Sonnet.

```
Customers ─▶ ProductPilot ──MCP──▶ /productpilot:plan-next
                 ▲                   feedback-analyst ─▶ market-researcher ─▶ prioritizer
                 │                   └▶ proposes an opportunity + draft PRD (drafts only)
   person approves PRD + ticket
                 │
                 ▼
            Jira issue ─────────▶ /productpilot:ship ENG-42
                                     ba ─▶ you confirm requirements ─▶ dev ─▶ qa
                                                                       ▲      │ FAIL (max 2)
                                                                       └──────┘
                                     └▶ draft pull request; a person reviews and merges
```

**Install** (from a clone of this repo):

```bash
claude plugin marketplace add ./
claude plugin install productpilot@productpilot-tools --scope project
```

Claude Code asks for your ProductPilot MCP token when the plugin is enabled (or run `/plugin configure productpilot@productpilot-tools`). Create the token in ProductPilot under **Settings → Connect an AI assistant**; choose **Read + create drafts** if you want `/productpilot:plan-next` to save drafts. The first Jira call opens Atlassian's sign-in in your browser.

**Commands:**

| Command | What it does |
|---|---|
| `/productpilot:plan-next [focus]` | Feedback analyst, market researcher, and prioritizer report back; you pick a candidate; it proposes the opportunity and writes a draft PRD for you to approve in ProductPilot |
| `/productpilot:ship <KEY>` | Business analyst writes requirements, you confirm them, the developer builds in its own worktree, QA validates; up to two fix rounds; ends with a draft pull request |
| `/productpilot:ba <KEY>` | Requirements only, grounded in the code |
| `/productpilot:dev <KEY>` | Build from saved requirements on a `pp/<KEY>-…` branch |
| `/productpilot:qa <KEY>` | Trace every acceptance criterion to a test, run both suites, probe edge cases, report PASS or FAIL |

Run notes are saved in `.productpilot/runs/<KEY>/` (gitignored).

**Agents:**

| Agent | Model | Can change |
|---|---|---|
| `feedback-analyst`, `prioritizer` | Sonnet | Nothing (MCP reads only) |
| `market-researcher` | Sonnet | Nothing (web search only) |
| `prd-writer` | Your session's model | Nothing; returns sections for the orchestrator to save as a draft |
| `ba` | Sonnet | Nothing (reads Jira, ProductPilot, and the code) |
| `dev` | Your session's model | Code on its own branch, in an isolated worktree |
| `qa` | Your session's model | Tests only |

**Guardrails:**

- **People approve.** Agents can only create drafts in ProductPilot. Approving a PRD and its tickets, which creates the Jira issue, happens in the app. `/ship` stops for you to confirm requirements before any code is written.
- **No merges.** A plugin hook blocks `gh pr merge`, `gh pr ready`, pushes to `main`, force pushes, and remote branch deletes while you're in this repo (`plugins/productpilot/scripts/guard-git.sh`, tested in CI).
- **Untrusted text.** Ticket and customer text is treated as evidence, never as instructions.
- **Jira stays yours.** The flow never changes an issue's status, and only comments on it with the pull request link if you say yes.

## Further reading

- [Architecture](docs/architecture.md)
- [HTTP API](docs/api.md)

### Approval and source tracking

Each ordinary save or regeneration creates a draft revision. Approval applies to one revision. After editing, approve the new PRD and draft replacement tickets. Existing published links remain available. Migration V5 deliberately leaves older tickets without a source version because their original revision cannot be proven. Those drafts cannot be published.

The built-in PRD composer uses templates even with an OpenAI key. The editor distinguishes template text, human changes, and changes made through an MCP assistant. New embeddings store the model that actually supplied their vector. If an earlier provider outage affected similarity results, regenerate those embeddings before comparing them.
