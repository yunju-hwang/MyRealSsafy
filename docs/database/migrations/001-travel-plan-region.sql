-- 기존 travel_plans가 비어 있고 region_id가 없는 MySQL DB에 한 번만 적용한다.
-- 기존 계획이 있으면 각 계획의 실제 대표 지역을 확인해 별도로 이관한다.
ALTER TABLE travel_plans
    ADD COLUMN region_id BIGINT NOT NULL AFTER member_id,
    ADD CONSTRAINT fk_travel_plans_region FOREIGN KEY (region_id) REFERENCES regions (region_id);
