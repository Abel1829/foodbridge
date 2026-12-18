package com.foodbridge.dto;

import java.util.Map;

/** One error shape for the whole API. {@code fields} is only set for validation errors. */
public record ApiError(String code, String message, Map<String, String> fields) {
}
