ALTER TABLE reclamation_history
    ADD COLUMN old_value VARCHAR(64) NULL,
    ADD COLUMN new_value VARCHAR(64) NULL;
