package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.member.dto.TravelPreference;
import java.util.List;

/** 이동 1분을 몇 원으로 볼지에 따라 요금과 시간의 균형이 달라진다. */
enum TransportStyle {
    CHEAPEST("짠돌이", 50), BALANCED("균형", 200), FASTEST("효율", 1_000);

    final String label;
    final long wonPerMinute;

    TransportStyle(String label, long wonPerMinute) {
        this.label = label;
        this.wonPerMinute = wonPerMinute;
    }

    /** 플래너에서 고른 취향 문구를 해석한다. 이동과 관련된 표현이 없으면 null이다. */
    static TransportStyle fromThemes(List<String> themes) {
        if (themes == null) return null;
        String text = String.join(" ", themes).toUpperCase(java.util.Locale.ROOT);
        if (text.matches("(?s).*시간\\s*절약.*")) return FASTEST;
        if (text.matches("(?s).*(짠돌|짠순|절약|저렴|최저가|알뜰|FRUGAL|SAVINGS|BUDGET|CHEAP).*")) return CHEAPEST;
        if (text.matches("(?s).*(효율|빠른|빠르게|최단|FASTEST|EFFICIEN|SPLURGE).*")) return FASTEST;
        if (text.matches("(?s).*(가성비|균형|BALANCED|VALUE).*")) return BALANCED;
        return null;
    }

    /** 회원이 저장한 소비 성향, 1순위, 여행 속도 순으로 판단한다. */
    static TransportStyle fromSaved(List<TravelPreference> saved) {
        if (has(saved, "SPENDING_STYLE", "FRUGAL") || has(saved, "PRIORITY_1", "SAVINGS")) return CHEAPEST;
        if (has(saved, "SPENDING_STYLE", "SPLURGE")) return FASTEST;
        if (has(saved, "SPENDING_STYLE", "VALUE")) return BALANCED;
        if (has(saved, "PACE", "PACKED") || has(saved, "PACE", "FULL_DAY")) return FASTEST;
        return has(saved, "SPENDING_STYLE", "SELECTIVE") ? BALANCED : null;
    }

    private static boolean has(List<TravelPreference> saved, String type, String value) {
        return saved.stream().anyMatch(item -> type.equals(item.type()) && value.equals(item.value()));
    }
}
