package com.ssafy.myrealssafy.attraction.news;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TourismNewsService {
    private final TourismNewsMapper mapper;

    TourismNewsService(TourismNewsMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Page list(Long regionId, int page, int size) {
        long count = mapper.count(regionId);
        long offset = (long) page * size;
        var content = offset < count ? mapper.list(regionId, size, offset) : List.<TourismNewsMapper.News>of();
        long totalPages = (count + size - 1) / size;
        return new Page(content, page, size, count, totalPages, (long) page + 1 < totalPages);
    }

    record Page(List<TourismNewsMapper.News> content, int page, int size, long totalElements, long totalPages,
                boolean hasNext) {}
}
