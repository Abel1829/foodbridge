package com.foodbridge.dto;

import com.foodbridge.enums.DonationStatus;
import com.foodbridge.enums.RequestStatus;
import java.time.Instant;

/**
 * A request as its receiver (or the approving donor) sees it.
 * pickupAddress is filled only when the request is APPROVED; otherwise it is null.
 */
public record RequestResponse(
        Long id,
        Long donationId,
        String donationTitle,
        DonationStatus donationStatus,
        RequestStatus status,
        String message,
        Instant requestedAt,
        Instant updatedAt,
        String pickupAddress) {
}
