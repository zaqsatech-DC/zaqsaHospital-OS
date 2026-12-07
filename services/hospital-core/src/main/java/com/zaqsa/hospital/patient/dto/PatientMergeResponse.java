package com.zaqsa.hospital.patient.dto;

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
public class PatientMergeResponse {
    private UUID auditId;
    private UUID sourcePatientId;
    private String sourceUhid;
    private UUID targetPatientId;
    private String targetUhid;
    private int transferredAllergies;
    private int transferredConsents;
    private int transferredDocuments;
    private Instant mergedAt;
    private PatientDto targetPatient;
}
