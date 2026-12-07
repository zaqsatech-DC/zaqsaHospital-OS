package com.zaqsa.hospital.radiology.dto;

import com.zaqsa.hospital.radiology.entity.Modality;
import com.zaqsa.hospital.radiology.entity.RadiologyPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderScanRequest {

    @NotNull(message = "encounterId is required")
    private Long encounterId;

    @NotNull(message = "patientId is required")
    private Long patientId;

    @NotNull(message = "modality is required")
    private Modality modality;

    @NotBlank(message = "studyDescription is required")
    @Size(max = 500, message = "studyDescription must not exceed 500 characters")
    private String studyDescription;

    private String indication;

    private RadiologyPriority priority;

    @NotNull(message = "orderedBy is required")
    private Long orderedBy;

    private Long radiologistId;

    private String contraindications;
}
