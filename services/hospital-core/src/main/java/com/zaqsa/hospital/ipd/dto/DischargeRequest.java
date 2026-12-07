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
public class DischargeRequest {

    @NotBlank(message = "Discharge summary is required")
    private String dischargeSummary;

    /**
     * Expected values: HOME, REHAB, TRANSFER_OUT, AMA, EXPIRED
     */
    @Builder.Default
    private String disposition = "HOME";

    private Boolean expired = false;

    private String dischargedBy;
}
