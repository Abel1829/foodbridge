package com.foodbridge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record DonationCreateRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 150) String title,
        @Size(max = 5000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @NotBlank @Size(max = 30) String unit,
        @NotBlank @Size(max = 255) String pickupAddress,
        @NotNull @Future Instant availableUntil,
        Instant expiryOrUseBy,
        // Required on purpose: if unknown, the donor must say "unknown".
        @NotBlank @Size(max = 2000) String allergenInfo){
}
