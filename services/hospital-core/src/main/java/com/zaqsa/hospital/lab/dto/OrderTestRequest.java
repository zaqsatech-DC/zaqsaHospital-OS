package com.zaqsa.hospital.lab.dto;

import com.zaqsa.hospital.lab.entity.LabPriority;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderTestRequest {

    @NotNull(message = "encounterId is required")
    private Long encounterId;

    @NotNull(message = "patientId is required")
    private Long patientId;

    @NotNull(message = "testId is required")
    private Long testId;

    private LabPriority priority;

    @NotNull(message = "orderedBy is required")
    private Long orderedBy;

    private String specimen;

    private String clinicalInfo;
}
