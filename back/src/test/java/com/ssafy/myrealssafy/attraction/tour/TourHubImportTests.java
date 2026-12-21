package com.ssafy.myrealssafy.attraction.tour;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class TourHubImportTests {
    private static final TourHubImportCommand.Hub HUB = new TourHubImportCommand.Hub(
            "26350", "sample", "해운대 해수욕장", 3, new BigDecimal("35.158695"), new BigDecimal("129.160370"));

    @Test
    void normalizesSpacingSeparatorsAndUnicodeForms() {
        assertEquals(TourHubImportCommand.normalizedName("ＡＢＣ/센텀 시티점"),
                TourHubImportCommand.normalizedName("abc 센텀시티점"));
    }

    @Test
    void recognizesNamsanTowerAliasesWithoutMergingPalaceEntrances() {
        assertEquals(TourHubImportCommand.normalizedName("남산서울타워"), TourHubImportCommand.normalizedName("N서울타워"));
        assertEquals(TourHubImportCommand.normalizedName("남산서울타워"), TourHubImportCommand.normalizedName("남산타워"));
        org.junit.jupiter.api.Assertions.assertNotEquals(TourHubImportCommand.normalizedName("경복궁"),
                TourHubImportCommand.normalizedName("신무문/경복궁"));
    }

    @Test
    void linksNearbyNameMatchAndLeavesAmbiguousOrDistantCandidatesUnlinked() {
        var nearby = new TourHubImportCommand.LocalAttraction(10, "해운대해수욕장", 35.158700, 129.160370, "26350");
        var wrongDistrict = new TourHubImportCommand.LocalAttraction(11, "해운대해수욕장", 35.158695, 129.160370, "26500");
        var distant = new TourHubImportCommand.LocalAttraction(12, "해운대해수욕장", 35.180000, 129.160370, "26350");
        var ambiguous = new TourHubImportCommand.LocalAttraction(13, "해운대해수욕장", 35.158750, 129.160390, "26350");

        assertEquals(10L, TourHubImportCommand.match(HUB, List.of(nearby, wrongDistrict, distant)));
        assertNull(TourHubImportCommand.match(HUB, List.of(wrongDistrict, distant)));
        assertNull(TourHubImportCommand.match(HUB, List.of(nearby, ambiguous)));
    }
}
