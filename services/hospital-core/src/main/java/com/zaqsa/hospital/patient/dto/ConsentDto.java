package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.PatientConsent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class ConsentDto {

    private UUID id;
    private UUID patientId;

    @NotNull(message = "Consent type is required")
    private PatientConsent.ConsentType consentType;

    private PatientConsent.ConsentStatus status;

    @Size(max = 255)
    private String purpose;

    @Size(max = 30)
    private String policyVersion;

    private Instant grantedAt;
    private Instant expiresAt;
    private Instant revokedAt;

    @Size(max = 255)
    private String revocationReason;

    @Size(max = 150)
    private String signedBy;

    @Size(max = 150)
    private String witnessName;

    @Size(max = 500)
    private String documentUrl;

    private String ipAddress;
    private Instant createdAt;
    private Instant updatedAt;
}
