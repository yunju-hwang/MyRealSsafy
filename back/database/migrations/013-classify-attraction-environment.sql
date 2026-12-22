-- 관광지 이름으로 실내외를 분류한다. 비 예보 대체 제안과 AI 일정 생성이 이 값을 사용한다.
-- 이름만으로 판단하기 어려운 곳은 UNKNOWN으로 남기고, 이미 분류된 값은 바꾸지 않는다.
-- 천문대·도서관·공연장·수영장은 실내여도 비 오는 날 대체 관광지로 맞지 않아 분류하지 않는다.
-- 관광지를 새로 수집한 뒤 다시 실행해도 된다. 쇼핑(38)·음식점(39)·축제(15)는 분류하지 않는다.
UPDATE attractions AS a
JOIN (
    SELECT attraction_id,
        CASE
            WHEN type_id IN (12, 14) AND title NOT REGEXP '야외|도서관'
                    AND name REGEXP '(박물관|미술관|전시관|기념관|과학관|문학관|체험관|생태관|역사관|홍보관|수족관|아쿠아리움|뮤지엄)$|뮤지엄 '
                THEN 'INDOOR'
            WHEN type_id = 12 AND title NOT REGEXP '실내|지하|온천|스파|동굴'
                    AND name NOT REGEXP '(공사|회사|청사|본사|역사|관사|여행사)$' AND (
                    name REGEXP '(해수욕장|해변|해안|해안도로|해안산책로|몽돌해변|갯벌|폭포|계곡|유원지|호수|저수지|수변공원|공원|광장|수목원|식물원|휴양림|자연휴양림|숲|숲길|둘레길|산책로|올레|올레길|탐방로|등산로|벚꽃길|가로수길|오름|습지|섬|항|포구|등대|출렁다리|스카이워크|산성|읍성|성곽|고분군|왕릉|벽화마을|한옥마을|민속마을|문화마을|거리)$'
                    OR name REGEXP '^[가-힣]{1,4}(산|봉|사|암)$'
                    OR title REGEXP '국립공원|도립공원|군립공원|국가지질공원|둘레길|올레 ?[0-9]+코스')
                THEN 'OUTDOOR'
            WHEN type_id = 28 AND title NOT REGEXP '실내|스크린' AND (
                    name REGEXP '(캠핑장|야영장|오토캠핑장|글램핑장|낚시터|골프장|파크골프장|컨트리클럽|골프클럽|눈썰매장|스키장|래프팅|트레킹|둘레길|숲길|해수욕장|유원지|승마장|서핑|패러글라이딩)$'
                    OR title REGEXP '둘레길|해파랑길|남파랑길|서해랑길|올레 ?[0-9]+코스|바래길')
                THEN 'OUTDOOR'
            ELSE 'UNKNOWN'
        END AS environment
    FROM (
        SELECT attraction_id, type_id, title,
            TRIM(REGEXP_REPLACE(title, '[(\\[（][^)\\]）]*[)\\]）]', '')) AS name
        FROM attractions
        WHERE indoor_type = 'UNKNOWN'
    ) AS named
) AS classified ON classified.attraction_id = a.attraction_id
SET a.indoor_type = classified.environment
WHERE a.indoor_type = 'UNKNOWN' AND classified.environment <> 'UNKNOWN';
