package com.zaqsa.hospital.lab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcknowledgeCriticalRequest {

    @NotNull(message = "acknowledgedBy (clinician userId) is required")
    private Long acknowledgedBy;

    private String notes;
}
