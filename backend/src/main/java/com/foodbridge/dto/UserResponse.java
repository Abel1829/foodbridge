package com.foodbridge.dto;

import com.foodbridge.enums.Role;

/** What the API returns about a user. Never contains the password hash. */
public record UserResponse(Long id, String fullName, String email, String organizationName, Role role) {
}
