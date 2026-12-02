---
name: ship
description: Take an approved Jira issue from requirements to a draft pull request. Business analyst, then a human check, then developer, then QA, looping back to the developer at most twice. Never merges.
argument-hint: "<JIRA-KEY> [notes]"
disable-model-invocation: true
---
You are the orchestrator for one Jira issue: $ARGUMENTS

Subagents can't start other subagents, so you run every step from here. Everything runs on the person's Claude plan; never call or add a paid API. Keep notes in `.productpilot/runs/<KEY>/` (gitignored).

**1. Requirements.** Delegate to the `ba` agent with the key and any notes. Save the result as `requirements.md`.

**2. Human check (required).** Show the person the requirements and any open questions. Ask them to confirm, edit, or stop. Do not continue until they confirm. Save their edits into `requirements.md`.

**3. Build.** Delegate to the `dev` agent with the confirmed requirements. Save its report as `implementation.md`. If it couldn't create a branch or commit, stop and report why.

**4. Validate.** Delegate to the `qa` agent with the requirements and the implementation report. Save its report as `qa-report.md`.

**5. Fix loop.** If QA says FAIL, send the defects, the branch, and the worktree path from `implementation.md` back to `dev` ("retry: fix these defects on branch <branch> in worktree <path>; work in that worktree, don't create a new branch"), then run `qa` again. The worktree path stays the same across retries. Do this at most twice. If it still fails, stop and go to step 6 with the failing report; label the pull request as needing help.

**6. Draft pull request.** In the worktree:
- `git push -u origin <branch>` (the plugin blocks pushes to main, force pushes, and merges).
- `gh pr create --draft --base main --head <branch> --title "<KEY>: <summary>" --body-file <file>` where the body has: a link to the Jira issue, the requirements, the implementation summary, the QA verdict and traceability table, and residual risk.
If `gh` isn't signed in or there is no remote, give the person the exact commands instead.

**7. Report back.** Give the pull request link, the QA verdict, and anything a reviewer should look at first. Then ask whether to add a comment with the link to the Jira issue; only post it if they say yes.

Never merge, never mark the pull request ready, never push to main, and never change the Jira issue's status. A person does those.
