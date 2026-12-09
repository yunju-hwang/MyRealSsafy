package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.dto.PlannerConditions;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
class ChatbotPlannerTool {
    static final String NAME = "preparePlanner";
    private final AttractionCatalogService catalog;

    ChatbotPlannerTool(AttractionCatalogService catalog) {
        this.catalog = catalog;
    }

    PlannerConditions prepare(Query query) {
        if (query == null) return null;
        var regions = catalog.regions(null);
        String region = query.regionName() == null ? "" : query.regionName().strip();
        var matches = regions.stream().filter(row -> row.regionName().equals(region)).toList();
        if (matches.isEmpty() && !region.isEmpty()) {
            matches = regions.stream().filter(row -> ChatbotAttractionSearchTool.shortRegion(row.regionName())
                    .equals(ChatbotAttractionSearchTool.shortRegion(region))).toList();
        }
        Long regionId = matches.size() == 1 ? matches.get(0).regionId() : null;
        var conditions = new PlannerConditions(regionId, query.startDate(), query.endDate(), query.travelerCount(),
                null, null, null);
        try {
            AiPlannerMessageService.validate(conditions, regions);
            return conditions;
        } catch (ApiException ex) {
            return null;
        }
    }

    public record Query(String regionName, LocalDate startDate, LocalDate endDate, Integer travelerCount) {}
}
