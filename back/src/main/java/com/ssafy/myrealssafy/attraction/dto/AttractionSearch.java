package com.ssafy.myrealssafy.attraction.dto;

public record AttractionSearch(Long regionId, Integer typeId, String keyword, EnvironmentType environmentType,
                               boolean descending, boolean popular, int size, long offset) {

    public enum EnvironmentType {
        INDOOR, OUTDOOR, MIXED, UNKNOWN
    }
}
