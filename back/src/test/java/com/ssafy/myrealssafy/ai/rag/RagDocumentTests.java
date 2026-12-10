package com.ssafy.myrealssafy.ai.rag;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RagDocumentTests {
    @Test
    void splitsUnicodeWithoutTruncatingSurrogatePairs() {
        var result = RagDocumentService.split("가".repeat(700) + "🌱" + "나".repeat(102));
        assertEquals(List.of("가".repeat(700) + "🌱" + "나".repeat(99), "🌱" + "나".repeat(102)), result);
    }

    @Test
    void rejectsIncompatibleAndZeroVectors() {
        assertEquals(1.0, RagDocumentService.cosine(new float[]{1, 2}, new float[]{2, 4}), 0.00001);
        assertEquals(0.0, RagDocumentService.cosine(new float[]{1}, new float[]{1, 2}));
        assertEquals(0.0, RagDocumentService.cosine(new float[]{0}, new float[]{1}));
    }
}
