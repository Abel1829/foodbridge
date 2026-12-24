package com.foodbridge.dto;

import com.foodbridge.enums.DonationStatus;
import com.foodbridge.enums.RequestStatus;
import java.time.Instant;

public record RequestResponse(
        Long id,
        Long donationId,
        String donationTitle,
        DonationStatus donationStatus,
        RequestStatus status,
        String message,
        Instant requestedAt,
        Instant updatedAt){
}
