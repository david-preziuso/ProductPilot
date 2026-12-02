---
name: qa
description: Run the QA agent on a developer branch for a Jira issue. It traces every acceptance criterion to a test, runs the full suites, probes edge cases, and reports PASS or FAIL.
argument-hint: "<JIRA-KEY>"
disable-model-invocation: true
---
Issue: $ARGUMENTS

Read `.productpilot/runs/<KEY>/requirements.md` and `.productpilot/runs/<KEY>/implementation.md`. If either is missing, say which command to run first and stop.

Delegate to the `qa` agent with both documents. Save its report to `.productpilot/runs/<KEY>/qa-report.md` and show the person the verdict and any defects.
