# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

The primary user is a founder or product manager at an early-stage startup. They collect customer feedback across a website, support, and email, and their job is to turn that scattered feedback into a product decision and engineering work.

## Product Purpose

ProductPilot turns customer feedback into product decisions and engineering work. It is a side-project MVP for an early-stage team: no revenue, no funding round, and no customer count to claim.

The product is three jobs. Collect brings feedback into one workspace. Understand suggests type and urgency, groups feedback only after a person confirms it, and scores the problem from customers, frequency, and judgments the team enters. Execute keeps verified quotes in an editable requirements document, drafts a ticket after a person approves it, and shows a roadmap card that moves only when someone moves it.

Success is a startup spending less time organizing feedback and more time building what customers asked for, with the original evidence still attached.

## Positioning

The customer's words are still there when engineering starts. A quote is kept only when it is a substring of the stored note, and saving an edit does not overwrite that evidence. A person confirms the group, the score inputs, and the ticket. The software suggests; it does not make the product decision.

That attachment and those approval gates are how this MVP is built. They are not a claim of proven advantage over other products.

## Operating Context

A startup uses a signed-in workspace and an embeddable widget on its own site. Feedback also arrives as a support ticket, from a teammate, or from inbound email. The working path is collect, analyze, decide, then hand off: dashboard, inbox, classification, recurring themes, a scored opportunity, an editable requirements document, a draft engineering ticket, and a roadmap. The demonstration workspace is the fictional company Northstar Analytics. One running example is the Bulk report export problem.

## Capabilities and Constraints

Preserve the existing functional web application, the embeddable feedback widget, the backend architecture, and the end-to-end workflows. Existing layouts and styling may evolve. Functional behavior, data integrity, and integration contracts stay intact.

Keep evidence traceability, deterministic prioritization, human approval gates, workspace isolation, and transparency when a capability is simulated. Themes stay suggestions until a person confirms them. Missing score inputs are excluded and the remaining weights are renormalized. A quote is kept only when it is a substring of the stored note. Editing a requirements document cannot overwrite that evidence.

Intake is the public widget, the shared inbox, support tickets, a teammate, and inbound email. Tickets are drafts until a person approves issue creation. A GitHub issue is created only after the requirements document is approved and the person confirms. A second publish of the same ticket is rejected. Roadmap cards move only when a person moves them. The conversational workspace cannot move the roadmap.

The AI workspace answers only from stored records and stays labeled as not a live model call, even when an OpenAI key is set. Classification, similarity, GitHub issue creation, and inbound email are simulated unless credentials are configured, and the product must keep saying so. Outbound email is not connected.

Free, $49, and $149 are untested pricing hypotheses from the pitch. They are not an offer a customer can buy, not revenue, and not a forecast.

The Northstar demo is synthetic. Do not invent customers, metrics, or capabilities. Marketing and portfolio materials must accurately represent the functioning application.

## Brand Commitments

The product name is ProductPilot. The tagline is "Turn customer feedback into product decisions and engineering work."

The brand should feel modern, intelligent, trustworthy, and professional, with the visual quality of a polished B2B SaaS platform. Prioritize clarity, strong typography, intuitive navigation, accessible interfaces, consistent components, and purposeful visual hierarchy. Existing visual styling may evolve. These product and trust principles stay binding: evidence traceability, explainable prioritization, human approval, and transparency around simulated capabilities.

Voice: do not name competing products, do not claim a measured market or a proven advantage, and do not invent customers, revenue, or adoption.

Northstar Analytics is a fictional demo workspace, not a customer.

## Evidence on Hand

Synthetic Northstar workspace data, including the Bulk report export opportunity (7 distinct customers, 8 linked submissions, score 83.19). Portfolio case study and pitch materials live under `docs/portfolio/` and `docs/pitch/`. Pitch prices (Free, $49, $149) are hypotheses. There are no real customers, revenue figures, funding, or adoption metrics. Do not fabricate them. Marketing and portfolio materials must match the functioning application and must not invent customer traction or capabilities.

## Product Principles

- Keep the customer's words attached from the inbox through the score, the requirements, and the ticket. A quote stays only when it appears in the stored note, and an edit cannot replace it.
- A person confirms the group, the score inputs, and the ticket. Recommendations do not commit the decision, create the GitHub issue, or move the roadmap.
- Priority is deterministic and explainable from the linked evidence and the weights a person set.
- Each startup's customer information stays inside its own workspace.
- The interface may evolve. Behavior, data, and integration contracts stay intact, simulated capabilities stay labeled, and public materials describe only what the application does.

## Accessibility & Inclusion

Accessible interfaces are a product priority. No specific accessibility standard was named.
