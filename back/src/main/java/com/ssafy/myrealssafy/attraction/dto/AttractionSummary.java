package com.ssafy.myrealssafy.attraction.dto;

import java.math.BigDecimal;

public record AttractionSummary(long attractionId, String name, int typeId, String address,
                                BigDecimal latitude, BigDecimal longitude, String environmentType,
                                String thumbnailUrl, boolean bookmarked) {}
