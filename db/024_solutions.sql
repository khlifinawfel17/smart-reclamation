CREATE TABLE IF NOT EXISTS ai_suggestion_feedback (
    analysis_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    suggestion_index INT NOT NULL,
    useful BOOLEAN NULL,
    action VARCHAR(10) NULL,
    comment VARCHAR(500) NULL,
    adapted_text VARCHAR(500) NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (analysis_id, author_id, suggestion_index),
    FOREIGN KEY (analysis_id) REFERENCES ai_analyses(id),
    FOREIGN KEY (author_id) REFERENCES app_users(id)
);
ALTER TABLE ai_analyses
    ADD COLUMN suggestions TEXT NULL,
    ADD COLUMN generated_at DATETIME(6) NULL;
