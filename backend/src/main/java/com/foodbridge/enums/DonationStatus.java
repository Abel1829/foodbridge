package com.foodbridge.enums;

/** EXPIRED is not stored: a listing past its deadline is treated as expired when it is read. */
public enum DonationStatus{
    AVAILABLE,
    RESERVED,
    COMPLETED,
    CANCELLED
}
