package com.zaqsa.hospital.ipd.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurgeryChecklistRequest {

    @Builder.Default
    private Boolean signInCompleted = false;

    @Builder.Default
    private Boolean timeOutCompleted = false;

    @Builder.Default
    private Boolean signOutCompleted = false;

    @NotBlank(message = "Verifier ID/name is required")
    private String verifiedBy;
}
