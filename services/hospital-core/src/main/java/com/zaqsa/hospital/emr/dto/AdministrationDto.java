package com.zaqsa.hospital.emr.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdministrationDto {
    private UUID id;
    private String tenantId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    @NotNull(message = "medicationOrderId is required")
    private UUID medicationOrderId;

    @NotNull(message = "scheduledAt is required")
    private Instant scheduledAt;

    private Instant administeredAt;
    private UUID administeredBy;
    private BigDecimal doseGiven;
    private String doseUnit;
    private String status;
    private Boolean escalated;
    private Instant escalatedAt;
    private String notes;
    private Instant createdAt;
}
