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
public class ReleaseBedRequest {

    @NotBlank(message = "Housekeeping verifier ID/name is required to release a bed")
    private String verifiedBy;

    @Builder.Default
    private Boolean cleaningVerified = false;
}
