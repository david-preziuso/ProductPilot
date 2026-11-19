# Architecture

ProductPilot is a modular monolith. One Spring Boot process owns authentication, workspace isolation, feedback, support, analysis, clustering, insights, scoring, the roadmap, PRDs, and provider adapters. Angular is the signed-in product. A separate vanilla script is the public widget.

```
browser ── Angular (4200) ── /api and /widget.js ── Spring Boot (8088)
                                                      │
                                                      ├── PostgreSQL 16 + pgvector
                                                      ├── OpenAI, only when a key is set
                                                      ├── GitHub Issues, only after approval
                                                      └── signed email webhook, simulated locally
```

## Tenancy

Every customer, feedback row, ticket, theme, opportunity, roadmap card, and PRD belongs to a workspace. Services call `WorkspaceAccess` before reading or writing, and repository queries include `workspace_id`. A user who is not a member receives 404 rather than another tenant's data. Registration creates a new workspace, a project, default priority weights, and demo-mode integration rows.

Passwords are BCrypt hashes. The API uses a stateless JWT. The token carries the user id, email, and name so the security filter does not query the database on every request.

## Feedback path

1. The widget posts to `POST /api/public/feedback` with the project's public id. There is no private credential in the script.
2. The handler rate-limits by IP, rejects oversized or invalid payloads, honors a honeypot field, and checks the `Origin` host against the project's allowed domains when an origin is present.
3. The row is stored, then classified. If OpenAI is not configured, `DemoAnalyzer` and `FeatureHasher` run instead.
4. A supporting quote is kept only when it is a substring of the original text. Customer text is wrapped so instruction-like phrases are not treated as system instructions.
5. An embedding is written to `feedback_embeddings` after the feedback row is flushed. Nearest neighbors become suggestions. A person confirms, splits, or merges a theme. Similarity alone never merges records.
6. Insights aggregate the stored rows. Distinct customers are counted by customer id, not by submission id.

## Scoring and planning

`PriorityScorer` is ordinary Java. Weights default to customers 25, frequency 20, urgency 20, alignment 15, impact 10, and effort 10. A missing factor is omitted and the remaining weights are renormalized. It is never filled in as zero, and revenue, effort, or strategy are not invented.

Creating an opportunity also creates a roadmap card. Dragging the card updates status and writes `roadmap_history`. The conversational workspace cannot move the roadmap.

A PRD is composed from the opportunity plus verified quotes. Suggested solution text is labeled `demo-suggestion` or `ai-suggestion`. Edits increment `prd_versions` and the previous evidence list is put back so a person cannot overwrite customer quotes by editing the document. Engineering tickets are drafted only after the PRD is approved. `POST .../publish` with `confirm: false` is rejected. A second publish of the same ticket is rejected.

## Adapters

| Concern | Live | Without credentials |
| --- | --- | --- |
| Classification and embeddings | OpenAI JSON output and `text-embedding-3-small` (128 dimensions) | Keyword classifier and hashed vectors in the same pgvector column |
| AI workspace | Retrieval over workspace rows | Same retrieval. Responses stay marked as not a live model call |
| GitHub | Token or OAuth, then the Issues API | `https://github.com/productpilot-demo/northstar/issues/{n}` stored locally |
| Email | HMAC-verified webhook | Settings simulator signs the same ingest path |

## Schema

Flyway migration `V1__init.sql` creates the workspace, customer, feedback, ticket, embedding, theme, opportunity, roadmap, weight, PRD, ticket draft, integration, analysis, and audit tables. Foreign keys, unique constraints, timestamps, and indexes enforce the relationships. Embeddings use `vector(128)` with a cosine HNSW index.

## Processes

`docker-compose.yml` runs Postgres, the backend jar, and an nginx image that serves the Angular build and proxies `/api` and `/widget.js`. Local development can run only Postgres in Docker and run Maven and `ng serve` on the host.
