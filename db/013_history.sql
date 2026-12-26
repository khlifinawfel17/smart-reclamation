ALTER TABLE reclamation_history
    ADD COLUMN event_type VARCHAR(32) NULL,
    ADD COLUMN previous_employee_id BIGINT NULL,
    ADD COLUMN next_employee_id BIGINT NULL;
