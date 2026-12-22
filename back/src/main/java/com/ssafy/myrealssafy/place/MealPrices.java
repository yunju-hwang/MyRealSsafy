package com.ssafy.myrealssafy.place;

import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 음식 가격 자료. 행정안전부 착한가격업소(2026년 9월 말 기준)에 등록된 가게는 실제 메뉴 가격을,
 * 그 밖의 가게는 한국소비자원 참가격의 전국 평균 외식비(2026년 9월)를 사용한다.
 */
@Service
public class MealPrices {
    private static final Pattern ROAD = Pattern.compile("([가-힣A-Za-z0-9·.]+(?:로|길))\\s*(?:지하\\s*)?(\\d+(?:-\\d+)?)");
    private static final Map<String, Integer> AVERAGES = averages();
    private final Map<String, List<Store>> stores = new HashMap<>();

    public MealPrices() {
        try (var input = MealPrices.class.getResourceAsStream("/place/good-price-restaurants.csv");
             var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null; ) {
                var cells = cells(line);
                var menus = new ArrayList<Menu>();
                for (int index = 5; index + 1 < cells.size(); index += 2) menus.add(new Menu(cells.get(index), Integer.parseInt(cells.get(index + 1))));
                stores.computeIfAbsent(cells.get(4), key -> new ArrayList<>()).add(new Store(cells.get(3), cells.get(1), List.copyOf(menus)));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static Map<String, Integer> averages() {
        var values = new LinkedHashMap<String, Integer>();
        values.put("삼계탕", 16_875);
        values.put("삼겹살", 17_906);
        values.put("칼국수", 9_071);
        values.put("냉면", 10_853);
        values.put("비빔밥", 10_330);
        values.put("김치찌개", 9_092);
        values.put("짜장", 7_233);
        values.put("자장", 7_233);
        values.put("김밥", 3_511);
        return values;
    }

    /** 도로명 주소와 상호가 모두 맞는 가게만 같은 곳으로 본다. */
    public Optional<Store> find(String name, String address) {
        if (name == null || address == null) return Optional.empty();
        var road = ROAD.matcher(address);
        if (!road.find()) return Optional.empty();
        return stores.getOrDefault(road.group(1) + " " + road.group(2), List.of()).stream()
                .filter(store -> address.contains(store.district()) && sameName(store.name(), name)).findFirst();
    }

    public static Optional<Integer> average(String text) {
        return AVERAGES.entrySet().stream().filter(entry -> text.contains(entry.getKey())).map(Map.Entry::getValue).findFirst();
    }

    /** 지점명이나 띄어쓰기만 다른 상호를 같은 이름으로 본다. */
    public static boolean sameName(String first, String second) {
        String a = plain(first), b = plain(second);
        return a.length() >= 2 && b.length() >= 2 && (a.startsWith(b) || b.startsWith(a));
    }

    public static boolean near(double latitude, double longitude, double otherLatitude, double otherLongitude) {
        return GeoDistance.meters(latitude, longitude, otherLatitude, otherLongitude) <= 150;
    }

    private static String plain(String name) { return name.replaceAll("\\([^)]*\\)|[^가-힣A-Za-z0-9]", "").replaceAll("본점$", ""); }

    static List<String> cells(String line) {
        var result = new ArrayList<String>();
        var cell = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < line.length(); index++) {
            char letter = line.charAt(index);
            if (letter == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    cell.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (letter == ',' && !quoted) {
                result.add(cell.toString());
                cell.setLength(0);
            } else {
                cell.append(letter);
            }
        }
        result.add(cell.toString());
        return result;
    }

    public record Menu(String name, int price) {}
    public record Store(String name, String district, List<Menu> menus) {}
}
