package com.zaqsa.hospital.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BloodUnitIssueDto {

    @NotNull(message = "Patient ID is required")
    private Long patientId;

    @NotBlank(message = "Recipient blood group is required (e.g. A+, O-)")
    private String recipientBloodGroup;
}
