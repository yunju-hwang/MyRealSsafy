package com.ssafy.myrealssafy.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TravelRecordServiceTests {
    private final TravelRecordMapper mapper = mock(TravelRecordMapper.class);
    private final TravelRecordService service = new TravelRecordService(mapper);

    @Test
    void createsPrivateRecordForOwnedVisitAndBlocksDuplicates() {
        when(mapper.lockVisitOwner(9)).thenReturn(11L);
        when(mapper.existsForVisit(9)).thenReturn(false, true);
        when(mapper.findByVisit(9)).thenReturn(row(false));
        assertEquals(TravelRecordService.Visibility.PRIVATE, service.create(11, 9, " 일기 ", "산책", null).visibility());
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ApiException.class, () -> service.create(11, 9, "일기", "산책", null)).status());
        verify(mapper).insert(9, "일기", "산책", false);
    }

    @Test
    void showsPublicRecordToGuestAndPrivateRecordOnlyToOwner() {
        when(mapper.find(3)).thenReturn(row(true), row(false), row(false));
        when(mapper.photos(3)).thenReturn(List.of(new TravelRecordMapper.Photo(2, "/photo.jpg", 0)));
        assertEquals(1, service.get(null, 3).photos().size());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.get(12L, 3)).status());
        assertEquals(TravelRecordService.Visibility.PRIVATE, service.get(11L, 3).visibility());
    }

    @Test
    void deletesPhotoMetadataAndRecordOnlyForOwner() {
        when(mapper.lockOwner(3)).thenReturn(11L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class, () -> service.delete(12, 3)).status());
        verify(mapper, never()).deletePhotos(3);
        service.delete(11, 3);
        var calls = inOrder(mapper);
        calls.verify(mapper).deletePhotos(3);
        calls.verify(mapper).softDelete(3);
    }

    @Test
    void onlyAcceptsHttpOrServicePathsForPhotos() {
        assertEquals("/uploads/records/a.jpg", TravelRecordService.validatePhotoUrl("/uploads/records/a.jpg"));
        assertEquals("https://example.com/a.jpg", TravelRecordService.validatePhotoUrl("https://example.com/a.jpg"));
        assertThrows(ApiException.class, () -> TravelRecordService.validatePhotoUrl("//example.com/a.jpg"));
        assertThrows(ApiException.class, () -> TravelRecordService.validatePhotoUrl("javascript:void(0)"));
    }

    private static TravelRecordMapper.Row row(boolean publicRecord) {
        return new TravelRecordMapper.Row(3, 9, 11, 7, "해변", "일기", "산책", publicRecord,
                Instant.EPOCH, Instant.EPOCH);
    }
}
