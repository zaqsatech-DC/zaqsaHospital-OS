package com.zaqsa.hospital.patient.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientMergeRequest {

    @NotNull(message = "Source patient ID is required")
    private UUID sourcePatientId;

    @NotNull(message = "Target master patient ID is required")
    private UUID targetPatientId;

    @Size(max = 255)
    private String reason;

    @Size(max = 100)
    private String mergedBy;

    private boolean preferSourceDemographics;
}
