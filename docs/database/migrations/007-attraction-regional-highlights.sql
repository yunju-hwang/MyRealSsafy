-- Content IDs can be seeded before the TourAPI catalog is imported.
CREATE TABLE IF NOT EXISTS attraction_regional_highlights (
    region_code VARCHAR(30) NOT NULL,
    content_id BIGINT NOT NULL,
    display_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (region_code, content_id),
    CONSTRAINT ck_regional_highlight_display_order CHECK (display_order > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Preserve any operator edits when this migration is reapplied.
INSERT INTO attraction_regional_highlights (region_code, content_id, display_order)
VALUES
    ('11', 126508, 1), -- 경복궁
    ('11', 126535, 2), -- 남산서울타워
    ('11', 126537, 3), -- 북촌한옥마을
    ('11', 127642, 4), -- 창덕궁과 후원
    ('11', 775394, 5), -- 광화문광장
    ('11', 129703, 6), -- 국립중앙박물관
    ('12', 1919548, 1), -- 순천만국가정원
    ('12', 127575, 2), -- 무등산국립공원(광주)
    ('26', 126081, 1), -- 해운대해수욕장
    ('26', 1997221, 2), -- 부산 감천문화마을
    ('26', 126078, 3), -- 광안리해수욕장
    ('26', 126848, 4), -- 해동용궁사
    ('26', 126658, 5), -- 태종대
    ('26', 1825843, 6), -- 국립해양박물관
    ('27', 132532, 1), -- 대구 서문시장
    ('27', 127659, 2), -- 팔공산 동화사지구
    ('27', 1115613, 3), -- 수성못 유원지
    ('28', 264512, 1), -- 인천 차이나타운
    ('28', 2465107, 2), -- 송도 센트럴파크
    ('28', 127585, 3), -- 월미도
    ('30', 741658, 1), -- 한밭수목원
    ('30', 129785, 2), -- 국립중앙과학관
    ('31', 128202, 1), -- 태화강 국가정원
    ('31', 127515, 2), -- 대왕암공원
    ('36110', 2675068, 1), -- 국립세종수목원
    ('36110', 1946955, 2), -- 세종호수공원
    ('41', 125555, 1), -- 수원 화성
    ('41', 125578, 2), -- 한국민속촌
    ('41', 127797, 3), -- 에버랜드
    ('43', 125913, 1), -- 도담삼봉
    ('43', 127916, 2), -- 청남대
    ('43', 2606296, 3), -- 청풍호반케이블카
    ('44', 125949, 1), -- 공주 공산성
    ('44', 125984, 2), -- 서동공원과 궁남지
    ('44', 129790, 3), -- 독립기념관
    ('47', 126166, 1), -- 경주 불국사
    ('47', 126207, 2), -- 경주 첨성대
    ('47', 894027, 3), -- 안동 하회마을
    ('47', 126216, 4), -- 경주 석굴암
    ('48', 126833, 1), -- 진주성
    ('48', 753306, 2), -- 동피랑마을
    ('48', 129479, 3), -- 바람의 언덕
    ('50', 126435, 1), -- 성산일출봉
    ('50', 127635, 2), -- 한라산
    ('50', 127490, 3), -- 협재해수욕장
    ('50', 127813, 4), -- 섭지코지
    ('50', 126438, 5), -- 천지연폭포
    ('51', 127586, 1), -- 설악산 외설악
    ('51', 128019, 2), -- 남이섬
    ('51', 128758, 3), -- 경포해수욕장
    ('51', 128757, 4), -- 정동진해변
    ('52', 147656, 1), -- 전주 경기전
    ('52', 1684836, 2), -- 군산근대역사박물관
    ('52', 126237, 3) -- 내장산국립공원
ON DUPLICATE KEY UPDATE content_id = attraction_regional_highlights.content_id;
