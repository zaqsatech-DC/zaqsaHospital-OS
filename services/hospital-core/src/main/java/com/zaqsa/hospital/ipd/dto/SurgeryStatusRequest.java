package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.SurgeryStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurgeryStatusRequest {

    @NotNull(message = "Target surgery status is required")
    private SurgeryStatus status;

    private String notes;
}
