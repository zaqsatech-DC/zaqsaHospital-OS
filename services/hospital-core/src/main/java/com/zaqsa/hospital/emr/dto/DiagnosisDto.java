package com.zaqsa.hospital.emr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosisDto {
    private UUID id;
    private String tenantId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    private UUID patientId;

    @NotBlank(message = "icd10Code is required")
    private String icd10Code;

    @NotBlank(message = "description is required")
    private String description;

    @NotBlank(message = "diagnosisType is required")
    private String diagnosisType;

    private Boolean isPrimary;

    @NotNull(message = "diagnosedBy is required")
    private UUID diagnosedBy;

    private Instant diagnosedAt;
    private String notes;
    private Instant createdAt;
}
