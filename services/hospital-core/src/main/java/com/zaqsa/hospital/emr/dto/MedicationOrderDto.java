package com.zaqsa.hospital.emr.dto;

import com.zaqsa.hospital.emr.entity.DrugRoute;
import com.zaqsa.hospital.emr.entity.MedStatus;
import jakarta.validation.constraints.NotBlank;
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
public class MedicationOrderDto {
    private UUID id;
    private String tenantId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    private UUID patientId;

    @NotBlank(message = "drugName is required")
    private String drugName;

    private String genericName;
    private String rxNormCode;

    @NotNull(message = "dose is required")
    private BigDecimal dose;

    @NotBlank(message = "doseUnit is required")
    private String doseUnit;

    @NotNull(message = "route is required")
    private DrugRoute route;

    @NotBlank(message = "frequency is required")
    private String frequency;

    private Integer durationDays;
    private Integer quantity;
    private String instructions;
    private MedStatus status;

    @NotNull(message = "orderedBy is required")
    private UUID orderedBy;

    private Instant orderedAt;
    private Instant startDate;
    private Instant endDate;
    private UUID heldBy;
    private Instant heldAt;
    private String holdReason;
    private UUID discontinuedBy;
    private Instant discontinuedAt;
    private String discontinueReason;
    private Instant createdAt;
    private Instant updatedAt;
}
