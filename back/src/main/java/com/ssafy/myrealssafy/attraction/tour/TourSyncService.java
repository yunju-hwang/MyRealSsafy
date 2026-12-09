package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.attraction.mapper.TourImportMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TourSyncService {
    private final TourImportService importer;

    public TourSyncService(@Value("${TOUR_API_KEY:}") String key, TourImportMapper mapper,
                           PlatformTransactionManager transactions) {
        importer = key.isBlank() ? null : new TourImportService(new TourApiClient(key.strip()), mapper,
                new TransactionTemplate(transactions));
    }

    public Result sync(String province, Integer typeId, int page, int size) {
        if (typeId != null && !TourAttraction.TYPES.containsKey(typeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "TourAPI 관광지 유형을 확인해 주세요.");
        }
        if (importer == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "TourAPI 인증키를 설정해 주세요.");
        }
        try {
            var result = importer.importPage(province, typeId, page, size);
            return new Result(result.total(), result.received(), result.inserted(), result.updated(), result.failed(), result.hasNext());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "TourAPI 시도 코드를 확인해 주세요.");
        } catch (IllegalStateException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "관광지 데이터를 가져오지 못했습니다.");
        }
    }

    public record Result(int total, int received, int inserted, int updated, int failed, boolean hasNext) {}
}
