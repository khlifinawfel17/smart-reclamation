ALTER TABLE reclamation_notes
    ADD COLUMN visibility VARCHAR(16) NOT NULL DEFAULT 'INTERNAL';

ALTER TABLE reclamation_history
    ADD COLUMN note_id BIGINT NULL,
    ADD CONSTRAINT uk_history_note UNIQUE (note_id),
    ADD CONSTRAINT fk_history_note FOREIGN KEY (note_id) REFERENCES reclamation_notes(id);
