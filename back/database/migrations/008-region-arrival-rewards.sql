CREATE TABLE IF NOT EXISTS region_arrival_rewards (
    region_code VARCHAR(2) NOT NULL PRIMARY KEY,
    region_name VARCHAR(100) NOT NULL,
    object_id BIGINT NOT NULL,
    FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS region_arrival_claims (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    member_object_id BIGINT NOT NULL UNIQUE,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code),
    FOREIGN KEY (member_object_id, member_id) REFERENCES member_objects (member_object_id, member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO island_objects (object_code, name, category, image_url)
VALUES ('REGION_ARRIVAL_11', '경복궁', 'LANDMARK', 'https://tong.visitkorea.or.kr/cms/resource/98/3487598_image2_1.jpg'),
       ('REGION_ARRIVAL_26', '광안대교', 'LANDMARK', 'https://tong.visitkorea.or.kr/cms/resource/77/3368477_image2_1.jpg')
ON DUPLICATE KEY UPDATE object_id = island_objects.object_id;

INSERT INTO region_arrival_rewards (region_code, region_name, object_id)
SELECT '11', '서울특별시', object_id FROM island_objects WHERE object_code = 'REGION_ARRIVAL_11'
UNION ALL
SELECT '26', '부산광역시', object_id FROM island_objects WHERE object_code = 'REGION_ARRIVAL_26'
ON DUPLICATE KEY UPDATE object_id = region_arrival_rewards.object_id;
