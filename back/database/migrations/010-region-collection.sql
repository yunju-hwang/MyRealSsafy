CREATE TABLE IF NOT EXISTS region_arrival_alerts (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE,
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO island_objects (object_code, name, category, image_url)
VALUES
    ('REGION_ARRIVAL_27', '대구 83타워', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_28', '인천대교', 'LANDMARK', '/landmarks/incheon-bridge-3d.png'),
    ('REGION_ARRIVAL_29', '무등산 주상절리대', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_30', '대전 한빛탑', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_31', '간절곶 소망우체통', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_41', '수원 화성', 'LANDMARK', '/landmarks/hwaseong-3d.png'),
    ('REGION_ARRIVAL_43', '단양 도담삼봉', 'LANDMARK', '/landmarks/dodam-3d.png'),
    ('REGION_ARRIVAL_44', '공주 무령왕릉', 'LANDMARK', '/landmarks/muryeong-3d.png'),
    ('REGION_ARRIVAL_46', '순천만 습지', 'LANDMARK', '/landmarks/suncheon-3d.png'),
    ('REGION_ARRIVAL_47', '경주 첨성대', 'LANDMARK', '/landmarks/cheomseongdae-3d.png'),
    ('REGION_ARRIVAL_48', '통영 거북선', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_50', '한라산', 'LANDMARK', '/landmarks/hallasan-3d.png'),
    ('REGION_ARRIVAL_51', '설악산', 'LANDMARK', '/landmarks/seoraksan-3d.png'),
    ('REGION_ARRIVAL_52', '전주 한옥마을', 'LANDMARK', '/landmarks/hanok-3d.png'),
    ('REGION_ARRIVAL_99', '독도 등대', 'LANDMARK', '/landmarks/trophy-3d.png')
ON DUPLICATE KEY UPDATE object_id = island_objects.object_id;

INSERT INTO region_arrival_rewards (region_code, region_name, object_id)
SELECT RIGHT(object_code, 2),
       CASE RIGHT(object_code, 2)
           WHEN '27' THEN '대구광역시' WHEN '28' THEN '인천광역시' WHEN '29' THEN '광주광역시'
           WHEN '30' THEN '대전·세종' WHEN '31' THEN '울산광역시' WHEN '41' THEN '경기도'
           WHEN '43' THEN '충청북도' WHEN '44' THEN '충청남도' WHEN '46' THEN '전라남도'
           WHEN '47' THEN '경상북도' WHEN '48' THEN '경상남도' WHEN '50' THEN '제주특별자치도'
           WHEN '51' THEN '강원특별자치도' WHEN '52' THEN '전북특별자치도' WHEN '99' THEN '울릉도·독도'
       END, object_id
FROM island_objects
WHERE object_code REGEXP '^REGION_ARRIVAL_(27|28|29|30|31|41|43|44|46|47|48|50|51|52|99)$'
ON DUPLICATE KEY UPDATE object_id = region_arrival_rewards.object_id;
