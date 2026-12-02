-- Approved tickets can now be published to GitHub or Jira.
ALTER TABLE generated_tickets
    ADD COLUMN issue_tracker VARCHAR(16),
    ADD COLUMN external_issue_key VARCHAR(64),
    ADD COLUMN external_issue_url VARCHAR(500);

-- Backfill tickets already published to GitHub.
UPDATE generated_tickets
SET issue_tracker = 'GITHUB',
    external_issue_key = '#' || github_issue_number,
    external_issue_url = github_issue_url
WHERE github_issue_number IS NOT NULL;
