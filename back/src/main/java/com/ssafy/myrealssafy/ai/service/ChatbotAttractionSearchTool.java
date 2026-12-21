package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ChatbotAttractionSearchTool {
    static final String NAME = "searchAttractions";
    private static final int CULTURAL_FACILITY_TYPE = 14;
    private final AttractionCatalogService catalog;

    ChatbotAttractionSearchTool(AttractionCatalogService catalog) {
        this.catalog = catalog;
    }

    SearchResult search(Query query) {
        if (query == null) return new SearchResult("INVALID_FILTER", List.of());
        String region = clean(query.regionName());
        String keyword = clean(query.keyword());
        if (region.length() > 50 || keyword.length() > 80 || (region.isEmpty() && keyword.isEmpty())) {
            return new SearchResult("INVALID_FILTER", List.of());
        }

        Long regionId = null;
        if (!region.isEmpty()) {
            var regions = catalog.regions(null);
            var matches = regions.stream().filter(row -> region.equals(row.regionName())).toList();
            if (matches.isEmpty()) {
                matches = regions.stream().filter(row -> shortRegion(region).equals(shortRegion(row.regionName()))).toList();
            }
            if (matches.size() != 1) {
                return new SearchResult(matches.isEmpty() ? "REGION_NOT_FOUND" : "REGION_AMBIGUOUS", List.of());
            }
            regionId = matches.get(0).regionId();
        }

        String searchKeyword = keyword.isEmpty() ? null : keyword;
        var results = find(regionId, null, searchKeyword, query.environmentType());
        if (results.isEmpty() && query.environmentType() == EnvironmentType.INDOOR) {
            Integer fallbackType = searchKeyword == null ? CULTURAL_FACILITY_TYPE : null;
            results = find(regionId, fallbackType, searchKeyword, EnvironmentType.UNKNOWN);
            if (!results.isEmpty()) {
                return new SearchResult("INDOOR_UNVERIFIED", results);
            }
        }
        return new SearchResult(results.isEmpty() ? "NO_RESULTS" : "OK", results);
    }

    private List<Attraction> find(Long regionId, Integer typeId, String keyword, EnvironmentType environmentType) {
        return catalog.search(regionId, typeId, keyword, environmentType,
                        0, 5, "popularity,desc", null).content().stream()
                .map(row -> new Attraction(row.attractionId(), row.name(), row.address(), row.environmentType()))
                .toList();
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    static String shortRegion(String value) {
        return value.replaceFirst("(특별자치도|특별자치시|광역시|특별시|도)$", "");
    }

    public record Query(String regionName, String keyword, EnvironmentType environmentType) {}
    public record Attraction(long attractionId, String name, String address, String environmentType) {}
    public record SearchResult(String status, List<Attraction> attractions) {}
}
