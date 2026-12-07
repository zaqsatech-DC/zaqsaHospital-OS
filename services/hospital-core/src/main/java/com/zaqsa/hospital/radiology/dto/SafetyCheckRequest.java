package com.zaqsa.hospital.radiology.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SafetyCheckRequest {

    @NotNull(message = "cleared flag is required")
    private Boolean cleared;

    private String contraindications;

    private String notes;
}
