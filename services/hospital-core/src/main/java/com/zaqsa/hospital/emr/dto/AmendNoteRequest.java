package com.zaqsa.hospital.emr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmendNoteRequest {

    @NotNull(message = "amendedBy is required")
    private UUID amendedBy;

    @NotBlank(message = "clinicianRole is required")
    private String clinicianRole;

    @NotBlank(message = "amendmentReason is required")
    private String amendmentReason;

    private String subjective;
    private String objective;
    private String assessment;
    private String plan;
    private String content;
}
