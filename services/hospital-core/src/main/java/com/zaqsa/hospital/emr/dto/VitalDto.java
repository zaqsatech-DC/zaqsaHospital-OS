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
public class VitalDto {
    private UUID id;
    private String tenantId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    private UUID patientId;

    @NotNull(message = "recordedBy is required")
    private UUID recordedBy;

    private Instant recordedAt;
    private BigDecimal temperatureC;
    private Integer heartRateBpm;
    private Integer systolicBp;
    private Integer diastolicBp;
    private Integer respiratoryRate;
    private Integer spo2Percent;
    private BigDecimal bloodGlucoseMgDl;
    private BigDecimal weightKg;
    private BigDecimal heightCm;
    private Integer painScore;
    private Boolean isCritical;
    private String criticalFlags;
    private String notes;
    private Instant createdAt;
}
