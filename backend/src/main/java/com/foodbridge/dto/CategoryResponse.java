package com.foodbridge.dto;

/** A food category, for the "new listing" form and the browse filter. */
public record CategoryResponse(Long id, String name, String description) {
}
