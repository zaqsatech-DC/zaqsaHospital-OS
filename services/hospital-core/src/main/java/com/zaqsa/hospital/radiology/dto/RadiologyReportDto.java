package com.zaqsa.hospital.radiology.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyReportDto {

    private Long id;
    private Long orderId;
    private String findings;
    private String impression;
    private String recommendations;
    private List<String> imageUrls;
    private String dicomStudyUid;
    private Integer version;
    private Boolean isCurrent;
    private Long reportedBy;
    private LocalDateTime reportedAt;
    private Long signedBy;
    private LocalDateTime signedAt;
    private String reportUrl;
}
