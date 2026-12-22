ALTER TABLE travel_records
    ADD COLUMN member_id BIGINT NULL AFTER visit_id,
    MODIFY COLUMN visit_id BIGINT NULL;

UPDATE travel_records r JOIN visit_records v ON v.visit_id = r.visit_id
SET r.member_id = v.member_id;

ALTER TABLE travel_records
    MODIFY COLUMN member_id BIGINT NOT NULL,
    ADD KEY ix_travel_records_member_created (member_id, deleted_at, created_at, record_id),
    ADD CONSTRAINT fk_travel_records_member FOREIGN KEY (member_id) REFERENCES members (member_id);
