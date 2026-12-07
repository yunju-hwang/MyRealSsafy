package com.ssafy.myrealssafy.global.api;

import java.time.Instant;

public record ErrorResponse(
        boolean success, String code, String message, Object data, Instant timestamp, String path
) {
    public static ErrorResponse of(String code, String message, String path) {
        return new ErrorResponse(false, code, message, null, Instant.now(), path);
    }
}
