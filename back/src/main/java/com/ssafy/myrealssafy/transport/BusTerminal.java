package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.Arrays;
import org.springframework.http.HttpStatus;

/**
 * 위치 기반 추천에 사용하는 주요 터미널. TAGO는 터미널 좌표를 제공하지 않아 근사 좌표를 함께 보관한다.
 * 터미널 ID는 실제 배차가 조회되는 값이며, 목록에 없는 터미널은 터미널 검색 API로 직접 조회할 수 있다.
 */
enum BusTerminal {
    SEOUL_GYEONGBU(BusTimetable.Type.EXPRESS, "NAEK010", "서울경부", "11", 37.5062, 127.0080),
    SEOUL_CENTRAL(BusTimetable.Type.EXPRESS, "NAEK021", "센트럴시티(서울)", "11", 37.5041, 127.0040),
    DONG_SEOUL(BusTimetable.Type.EXPRESS, "NAEK032", "동서울", "11", 37.5346, 127.0942),
    SUWON(BusTimetable.Type.EXPRESS, "NAEK110", "수원", "41", 37.2512, 127.0199),
    INCHEON(BusTimetable.Type.EXPRESS, "NAEK100", "인천", "28", 37.4424, 126.7008),
    GANGNEUNG(BusTimetable.Type.EXPRESS, "NAEK200", "강릉", "51", 37.7545, 128.8798),
    SOKCHO(BusTimetable.Type.EXPRESS, "NAEK230", "속초", "51", 38.1905, 128.5986),
    DONGHAE(BusTimetable.Type.EXPRESS, "NAEK210", "동해", "51", 37.5130, 129.1160),
    WONJU(BusTimetable.Type.EXPRESS, "NAEK240", "원주", "51", 37.3446, 127.9308),
    CHUNCHEON(BusTimetable.Type.EXPRESS, "NAEK250", "춘천", "51", 37.8632, 127.7186),
    DAEJEON(BusTimetable.Type.EXPRESS, "NAEK300", "대전복합", "30", 36.3504, 127.4367),
    YUSEONG(BusTimetable.Type.EXPRESS, "NAEK360", "유성복합", "30", 36.3555, 127.3293),
    CHEONAN(BusTimetable.Type.EXPRESS, "NAEK310", "천안", "44", 36.8195, 127.1560),
    SEJONG(BusTimetable.Type.EXPRESS, "NAEK352", "세종터미널", "36110", 36.4694, 127.2735),
    CHEONGJU(BusTimetable.Type.EXPRESS, "NAEK400", "청주(고속)", "43", 36.6257, 127.4310),
    GWANGJU(BusTimetable.Type.EXPRESS, "NAEK500", "광주(유·스퀘어)", "12", 35.1605, 126.8793),
    MOKPO(BusTimetable.Type.EXPRESS, "NAEK505", "목포", "12", 34.8129, 126.4176),
    YEOSU(BusTimetable.Type.EXPRESS, "NAEK510", "여수", "12", 34.7585, 127.7171),
    SUNCHEON(BusTimetable.Type.EXPRESS, "NAEK515", "순천", "12", 34.9476, 127.4914),
    JEONJU(BusTimetable.Type.EXPRESS, "NAEK602", "전주", "52", 35.8345, 127.1293),
    GUNSAN(BusTimetable.Type.EXPRESS, "NAEK610", "군산", "52", 35.9782, 126.7244),
    IKSAN(BusTimetable.Type.EXPRESS, "NAEK615", "익산", "52", 35.9316, 126.9441),
    BUSAN(BusTimetable.Type.EXPRESS, "NAEK700", "부산(노포)", "26", 35.2847, 129.0955),
    BUSAN_SASANG(BusTimetable.Type.EXPRESS, "NAEK703", "부산사상", "26", 35.1640, 128.9826),
    MASAN(BusTimetable.Type.EXPRESS, "NAEK705", "마산", "48", 35.2230, 128.5881),
    CHANGWON(BusTimetable.Type.EXPRESS, "NAEK710", "창원", "48", 35.2366, 128.6397),
    TONGYEONG(BusTimetable.Type.EXPRESS, "NAEK730", "통영", "48", 34.8847, 128.4168),
    ULSAN(BusTimetable.Type.EXPRESS, "NAEK715", "울산", "31", 35.5374, 129.3394),
    DONGDAEGU(BusTimetable.Type.EXPRESS, "NAEK801", "동대구", "27", 35.8780, 128.6300),
    GYEONGJU(BusTimetable.Type.EXPRESS, "NAEK815", "경주", "47", 35.8387, 129.2036),
    POHANG(BusTimetable.Type.EXPRESS, "NAEK830", "포항", "47", 36.0280, 129.3676),
    ANDONG(BusTimetable.Type.EXPRESS, "NAEK840", "안동", "47", 36.5744, 128.6760),
    GUMI(BusTimetable.Type.EXPRESS, "NAEK810", "구미", "47", 36.1226, 128.3526),
    DONG_SEOUL_INTERCITY(BusTimetable.Type.INTERCITY, "NAI0511601", "동서울", "11", 37.5346, 127.0942),
    SEOUL_NAMBU_INTERCITY(BusTimetable.Type.INTERCITY, "NAI0671801", "서울남부", "11", 37.4843, 127.0156),
    CHUNCHEON_INTERCITY(BusTimetable.Type.INTERCITY, "NAI2443501", "춘천", "51", 37.8632, 127.7186),
    WONJU_INTERCITY(BusTimetable.Type.INTERCITY, "NAI2638201", "원주", "51", 37.3446, 127.9308),
    SAMCHEOK_INTERCITY(BusTimetable.Type.INTERCITY, "NAI2592901", "삼척", "51", 37.4409, 129.1677),
    TAEBAEK_INTERCITY(BusTimetable.Type.INTERCITY, "NAI2600701", "태백", "51", 37.1740, 128.9870),
    JEONGSEON_INTERCITY(BusTimetable.Type.INTERCITY, "NAI2613201", "정선", "51", 37.3720, 128.6660),
    YUSEONG_INTERCITY(BusTimetable.Type.INTERCITY, "NAI3417501", "유성복합", "30", 36.3555, 127.3293),
    SEJONG_INTERCITY(BusTimetable.Type.INTERCITY, "NAI3015401", "세종시", "36110", 36.4694, 127.2735),
    POHANG_INTERCITY(BusTimetable.Type.INTERCITY, "NAI3776001", "포항", "47", 36.0133, 129.3496),
    BUSAN_SASANG_INTERCITY(BusTimetable.Type.INTERCITY, "NAI4696901", "부산서부(사상)", "26", 35.1640, 128.9826),
    GEOJE_INTERCITY(BusTimetable.Type.INTERCITY, "NAI5325101", "거제(고현)", "48", 34.8910, 128.6240),
    SAMCHEONPO_INTERCITY(BusTimetable.Type.INTERCITY, "NAI5255901", "삼천포", "48", 34.9395, 128.0775),
    GWANGJU_INTERCITY(BusTimetable.Type.INTERCITY, "NAI6193701", "광주(유·스퀘어)", "12", 35.1605, 126.8793),
    MOKPO_INTERCITY(BusTimetable.Type.INTERCITY, "NAI5864201", "목포", "12", 34.8129, 126.4176),
    SUNCHEON_INTERCITY(BusTimetable.Type.INTERCITY, "NAI5796001", "순천", "12", 34.9476, 127.4914),
    YEOSU_INTERCITY(BusTimetable.Type.INTERCITY, "NAI5971501", "여수", "12", 34.7585, 127.7171);

    final BusTimetable.Type type;
    final String id;
    final String label;
    final String regionCode;
    final double latitude;
    final double longitude;

    BusTerminal(BusTimetable.Type type, String id, String label, String regionCode, double latitude, double longitude) {
        this.type = type;
        this.id = id;
        this.label = label;
        this.regionCode = regionCode;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    static BusTerminal find(BusTimetable.Type type, String id) {
        return Arrays.stream(values()).filter(terminal -> terminal.type == type && terminal.id.equals(id)).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "BUS_TERMINAL_UNSUPPORTED",
                        "교통편 추천에서 제공한 터미널을 선택해 주세요."));
    }
}
