package com.ssafy.myrealssafy.attraction.service;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.AttractionType;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.Region;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttractionCatalogService {

    private final AttractionCatalogMapper mapper;

    public AttractionCatalogService(AttractionCatalogMapper mapper) {
        this.mapper = mapper;
    }

    public List<Region> regions(Long parentRegionId) {
        return mapper.findRegions(parentRegionId);
    }

    public List<AttractionType> types() {
        return mapper.findTypes();
    }

    @Transactional(readOnly = true)
    public AttractionPage search(Long regionId, Integer typeId, String keyword, EnvironmentType environmentType,
                                 int page, int size, String sort, Long memberId) {
        boolean descending = switch (sort) {
            case "name,asc" -> false;
            case "name,desc" -> true;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 관광지 정렬 방식입니다.");
        };
        String term = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var query = new AttractionSearch(regionId, typeId, term, environmentType, descending, size, (long) page * size);
        long total = mapper.count(query);
        List<AttractionSummary> content = query.offset() < total ? mapper.findPage(query, memberId) : List.of();
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new AttractionPage(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    public record AttractionPage(List<AttractionSummary> content, int page, int size, long totalElements,
                                 long totalPages, boolean hasNext) {}
}
