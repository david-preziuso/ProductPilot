# HTTP API

Base URL in local development: `http://localhost:8088`.

Authenticated routes expect `Authorization: Bearer <token>`. Errors use `{ "error", "message", "fields", "timestamp" }`. List endpoints that paginate return `{ "items", "page", "size", "total" }`. Enum values are their names, such as `FEATURE_REQUEST`.

Workspace paths start with `/api/workspaces/{workspaceId}`. The caller must be a member of that workspace.

## Authentication

| Method | Path | Body |
| --- | --- | --- |
| POST | `/api/auth/register` | `{ email, password, fullName }` |
| POST | `/api/auth/login` | `{ email, password }` |
| GET | `/api/auth/me` | — |

Register and login return `{ token, user, workspaces, system }`. `system` is `{ aiMode, githubMode, emailMode }` with values `LIVE`, `DEMO`, or `SIMULATOR`.

## Workspace

| Method | Path | Notes |
| --- | --- | --- |
| GET, PATCH | `/api/workspaces/{id}` | PATCH renames. Owner for sensitive changes |
| GET, POST | `.../members` | POST `{ email, role }` for an existing user |
| GET, PATCH | `.../project` | Public id, allowed domains, accent |
| GET | `.../priority-weights` | |
| PUT | `.../priority-weights` | Owner. Rescores opportunities |

## Public ingestion

`POST /api/public/feedback`

`{ projectId, name, email, description, kind, productArea?, title?, companyWebsite? }`

`kind` is `FEATURE_REQUEST`, `BUG`, `GENERAL`, or `SUPPORT_QUESTION`. `companyWebsite` is a honeypot. Rate limit defaults to 30 requests a minute per IP.

`POST /api/public/email/inbound` with header `X-ProductPilot-Signature` equal to the hex HMAC-SHA256 of the raw body. JSON fields: `projectPublicId`, `externalMessageId`, `threadId`, `fromEmail`, `fromName`, `subject`, `body`, `receivedAt`, `attachments`. Duplicate external ids are ignored. A matching thread appends to the existing ticket.

`GET /widget.js` serves the embeddable script. `GET /api/system/status` reports provider mode.

## Feedback, customers, tickets

| Method | Path |
| --- | --- |
| GET, POST | `.../feedback` |
| GET | `.../product-areas` |
| GET, PATCH | `.../feedback/{id}` |
| POST | `.../feedback/{id}/notes` `{ body }` |
| POST | `.../feedback/{id}/reanalyze?force=true` |
| GET | `.../themes` |
| POST | `.../themes/refresh` |
| POST | `.../themes` `{ title, feedbackIds }` |
| POST | `.../themes/{id}/confirm` |
| POST | `.../themes/merge` `{ sourceId, targetId }` |
| DELETE | `.../themes/{themeId}/feedback/{feedbackId}` |
| GET | `.../customers?q=` |
| GET | `.../customers/{id}` |
| GET, POST | `.../tickets` |
| GET, PATCH | `.../tickets/{id}` |
| POST | `.../tickets/{id}/notes` `{ body }` |
| POST | `.../email/simulate` |

Feedback list filters: `q`, `status`, `category`, `priority`, `productArea`, `source`, `page`, `size`, `sort`.

Feedback statuses: `NEW`, `TRIAGED`, `IN_PROGRESS`, `WAITING_ON_CUSTOMER`, `RESOLVED`, `CLOSED`.

Ticket statuses: `OPEN`, `PENDING`, `WAITING_ON_CUSTOMER`, `RESOLVED`, `CLOSED`. Resolving a ticket does not change the linked feedback status.

## Insights, opportunities, roadmap

`GET .../insights` accepts `from`, `to` (`YYYY-MM-DD`), `productArea`, `customerId`, `category`, `priority`.

| Method | Path |
| --- | --- |
| GET, POST | `.../opportunities` |
| GET, PATCH | `.../opportunities/{id}` |
| POST | `.../opportunities/{id}/feedback` `{ feedbackId }` |
| DELETE | `.../opportunities/{id}/feedback/{feedbackId}` |
| POST | `.../opportunities/merge` `{ sourceId, targetId }` |
| POST | `.../opportunities/rescore` |
| GET | `.../roadmap` |
| PATCH | `.../roadmap/{itemId}` `{ status, position }` |
| GET | `.../roadmap/{itemId}/history` |

Roadmap statuses: `UNDER_CONSIDERATION`, `RESEARCH`, `PLANNED`, `IN_DEVELOPMENT`, `SHIPPED`, `DECLINED`.

Scores include `scoreExplanation.factors` and `scoreExplanation.missing`.

## PRDs, tickets, GitHub, chat

| Method | Path | Notes |
| --- | --- | --- |
| POST | `.../opportunities/{id}/prd` | Returns the existing PRD unless `regenerate=true` |
| GET, PUT | `.../prds/{id}` | PUT `{ content, changeSummary, status }` |
| GET, POST | `.../prds/{id}/tickets` | POST requires status `APPROVED` |
| PATCH | `.../generated-tickets/{id}` | Edit before publish |
| POST | `.../generated-tickets/{id}/publish` | `{ confirm: true }` required |
| GET | `.../integrations/github` | `mode`, `repo`, `message` |
| POST | `.../integrations/github/connect` | OAuth URL, or an explanation when OAuth is not configured |
| PUT | `.../integrations/github` | `{ repo: "owner/name" }` |
| POST | `.../ai/chat` | `{ question }` → `{ answer, citations, uncertainty, demo }` |

PRD status is `DRAFT` or `APPROVED`. Generated ticket status is `DRAFT`, `APPROVED`, or `PUBLISHED`.
