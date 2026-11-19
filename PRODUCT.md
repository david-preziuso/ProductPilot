# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

The primary user is a founder or product manager at an early-stage startup. They collect customer feedback across a website, support, and email, and their job is to turn that scattered feedback into a product decision and engineering work.

## Product Purpose

ProductPilot is an AI-assisted product management platform. It centralizes customer feedback, identifies recurring problems, calculates an inspectable priority score, and drafts editable requirements and engineering tickets. Success is a startup spending less time organizing feedback and more time building what customers asked for, with the original evidence still attached.

## Positioning

Original customer quotes stay attached through the score, the requirements, and the engineering ticket. A person approves before work is committed. The software suggests; it does not make the product decision.

## Operating Context

A startup uses a signed-in workspace and an embeddable widget on its own site. Feedback also arrives from a teammate or from inbound email. The working path is collect, analyze, decide, then hand off: dashboard, inbox, classification, recurring themes, a scored opportunity, an editable requirements document, a draft engineering ticket, and a roadmap. The demonstration workspace is the fictional company Northstar Analytics. One running example is the Bulk report export problem.

## Capabilities and Constraints

Preserve the existing functional web application, the embeddable feedback widget, the backend architecture, and the end-to-end workflows. Existing layouts and styling may be redesigned. Functional behavior, data integrity, and integration contracts stay intact.

Keep evidence traceability, deterministic prioritization, human approval gates, and workspace isolation. Themes stay suggestions until a person confirms them. Missing score inputs are excluded and the remaining weights are renormalized. Tickets are drafts until a person approves issue creation. Roadmap cards move only when a person moves them.

The Northstar demo is synthetic. AI classification and similarity, GitHub issue creation, and email are simulated unless credentials are configured, and the product must keep saying so. Do not invent customers, metrics, or capabilities.

Undecided: no specific accessibility standard was set. Future interface work should improve visual consistency, navigation, responsiveness, accessibility, and general product polish.

## Brand Commitments

The product name is ProductPilot. Northstar Analytics is a fictional demo workspace, not a customer.

## Evidence on Hand

Synthetic Northstar workspace data, including the Bulk report export opportunity (7 distinct customers, 8 linked submissions, score 83.19). Portfolio case study and pitch materials live under `docs/portfolio/` and `docs/pitch/`. There are no real customers, revenue figures, or adoption metrics. Do not fabricate them.

## Product Principles

- Keep the customer's words attached from the inbox through the score, the requirements, and the ticket.
- A person confirms the group, the score inputs, and the ticket. Recommendations do not commit the decision.
- Priority is deterministic and explainable from the linked evidence and the weights a person set.
- Each startup's customer information stays inside its own workspace.
- The interface may be modernized. Behavior, data, and integration contracts may not, and simulated capabilities stay labeled.
