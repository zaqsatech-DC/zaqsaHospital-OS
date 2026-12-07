package com.zaqsa.hospital.billing.entity;

public enum ClaimStatus {
    DRAFT,
    PRE_AUTH_REQUESTED,
    PRE_AUTH_APPROVED,
    PRE_AUTH_REJECTED,
    SUBMITTED,
    UNDER_REVIEW,
    APPROVED,
    PARTIALLY_APPROVED,
    REJECTED,
    SETTLED
}
