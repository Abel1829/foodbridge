package com.foodbridge.dto;

import com.foodbridge.enums.DonationStatus;
import java.math.BigDecimal;
import java.time.Instant;

/** A listing as the API shows it. The donor's email, phone and address are never included. */
public record DonationResponse(
        Long id,
        String title,
        String description,
        Long categoryId,
        String categoryName,
        BigDecimal quantity,
        String unit,
        String pickupAddress,
        Instant availableUntil,
        Instant expiryOrUseBy,
        String allergenInfo,
        DonationStatus status,
        boolean expired,
        String donorName,
        Instant createdAt){
}
