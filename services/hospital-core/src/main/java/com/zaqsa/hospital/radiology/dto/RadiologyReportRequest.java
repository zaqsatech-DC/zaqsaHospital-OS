package com.zaqsa.hospital.radiology.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyReportRequest {

    @NotBlank(message = "findings are required")
    private String findings;

    @NotBlank(message = "impression is required")
    private String impression;

    private String recommendations;

    private List<String> imageUrls;

    private String dicomStudyUid;

    @NotNull(message = "reportedBy is required")
    private Long reportedBy;
}
