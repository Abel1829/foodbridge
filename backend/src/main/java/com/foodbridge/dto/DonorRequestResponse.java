package com.foodbridge.dto;

import com.foodbridge.enums.RequestStatus;
import java.time.Instant;

/** A request as the donor of the listing sees it. No receiver contact details. */
public record DonorRequestResponse(
        Long id,
        String receiverName,
        String message,
        RequestStatus status,
        Instant requestedAt) {
}
