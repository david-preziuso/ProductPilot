-- Historical drafts have no provable source version. Keep them visible but
-- require a new draft before publication. Published issue links stay intact.
ALTER TABLE generated_tickets ADD COLUMN prd_version INTEGER;
ALTER TABLE generated_tickets ADD CONSTRAINT fk_ticket_source_version
    FOREIGN KEY (prd_id, prd_version) REFERENCES prd_versions (prd_id, version_number)
    ON DELETE CASCADE;
