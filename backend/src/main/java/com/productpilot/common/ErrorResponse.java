package com.productpilot.common;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(String error, String message, Map<String, String> fields, Instant timestamp) {
    public static ErrorResponse of(String error, String message, Map<String, String> fields) {
        return new ErrorResponse(error, message, fields, Instant.now());
    }
}
