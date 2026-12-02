---
name: plan-next
description: Plan what to build next from ProductPilot feedback. Runs the feedback analyst, market researcher, and prioritizer, then saves a proposed opportunity and a draft PRD for a person to approve in ProductPilot.
argument-hint: "[period or product area, e.g. 'last 14 days' or 'Reports']"
disable-model-invocation: true
---
You are orchestrating ProductPilot's planning agents. Focus: $ARGUMENTS (if empty, use the last 30 days across all areas).

Everything here runs on the person's Claude plan. Do not call any paid API, and do not add one.

1. Delegate to the `feedback-analyst` agent with the focus above.
2. Pass its **Uncovered** themes (at most four) to the `market-researcher` agent. If there are none, stop and report that existing opportunities already cover the feedback.
3. Pass both results to the `prioritizer` agent.
4. Show the person the ranked table and the recommendation, and ask which candidate to propose (or none). Wait for the answer.
5. For the chosen candidate:
   - Call `propose_opportunity` with the title, problem statement, the supporting feedback ids, the rationale, and the prioritizer's inputs as `suggestedScoreInputs`.
   - Call `draft_prd` with the new opportunity id.
   - Delegate to the `prd-writer` agent with the opportunity id, then call `update_prd_draft` with the sections it returns.
   If a draft tool says the token is read-only, tell the person to create a "Read + create drafts" token in ProductPilot Settings and update the plugin's token setting, then stop.
6. Finish with: the opportunity and PRD ids, and a reminder that a person reviews the score and approves the PRD in ProductPilot. Approving a ticket there is what creates the Jira issue.

Never approve, publish, or score anything yourself; the tools don't allow it and the person decides.
