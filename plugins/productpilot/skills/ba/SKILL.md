---
name: ba
description: Run the business analyst on a Jira issue to get testable requirements grounded in the code, without building anything.
argument-hint: "<JIRA-KEY> [notes]"
---
Delegate to the `ba` agent with: $ARGUMENTS

Show the person its requirements document as it came back. If it lists open questions, ask them. Save the final version to `.productpilot/runs/<KEY>/requirements.md` (this folder is gitignored).
