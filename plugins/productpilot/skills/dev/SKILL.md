---
name: dev
description: Run the developer agent on confirmed requirements for a Jira issue. It builds on a new branch in its own worktree and commits, but never pushes.
argument-hint: "<JIRA-KEY>"
disable-model-invocation: true
---
Issue: $ARGUMENTS

Read `.productpilot/runs/<KEY>/requirements.md`. If it doesn't exist, tell the person to run `/productpilot:ba <KEY>` first and stop.

Delegate to the `dev` agent with the full requirements. Save its report to `.productpilot/runs/<KEY>/implementation.md` and show the person the branch, worktree path, and checks.
