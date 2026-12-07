package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.PatientAllergy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AllergyDto {

    private UUID id;
    private UUID patientId;

    @NotNull(message = "Allergen type is required")
    private PatientAllergy.AllergenType allergenType;

    @NotBlank(message = "Allergen name is required")
    @Size(max = 150)
    private String allergenName;

    @Size(max = 50)
    private String allergenCode;

    @Size(max = 255)
    private String reaction;

    @NotNull(message = "Severity is required")
    private PatientAllergy.Severity severity;

    private PatientAllergy.VerificationStatus verificationStatus;

    private LocalDate onsetDate;

    @Size(max = 64)
    private String recordedBy;

    @Size(max = 500)
    private String notes;

    @Builder.Default
    private boolean active = true;

    private Instant createdAt;
    private Instant updatedAt;
}
