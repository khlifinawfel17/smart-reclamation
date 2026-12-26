ALTER TABLE ai_analyses
    ADD COLUMN job_state VARCHAR(16) NOT NULL DEFAULT 'LEGACY',
    ADD COLUMN reason VARCHAR(300) NULL,
    ADD COLUMN duration_ms BIGINT NULL,
    ADD COLUMN error_code VARCHAR(32) NULL,
    ADD COLUMN started_at DATETIME(6) NULL,
    ADD COLUMN lease_token VARCHAR(36) NULL,
    ADD COLUMN accepted_at DATETIME(6) NULL,
    ADD INDEX ix_ai_jobs (job_state, id),
    ADD INDEX ix_ai_claim_latest (reclamation_id, id);
