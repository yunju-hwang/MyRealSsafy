ALTER TABLE travel_records
    ADD COLUMN content_format VARCHAR(10) NOT NULL DEFAULT 'PLAIN_TEXT' AFTER content,
    ADD CONSTRAINT ck_travel_records_content_format CHECK (content_format IN ('PLAIN_TEXT', 'MARKDOWN'));
