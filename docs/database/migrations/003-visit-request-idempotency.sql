ALTER TABLE visit_records
    ADD COLUMN request_hash CHAR(64) NULL AFTER request_key,
    ADD COLUMN response_snapshot JSON NULL AFTER request_hash;
