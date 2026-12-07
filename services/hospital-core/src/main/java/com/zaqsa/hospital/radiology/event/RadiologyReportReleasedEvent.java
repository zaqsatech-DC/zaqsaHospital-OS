package com.zaqsa.hospital.radiology.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyReportReleasedEvent {

    private String eventType;
    private Long orderId;
    private Long reportId;
    private Long encounterId;
    private Long patientId;
    private String modality;
    private String studyDescription;
    private String accessionNumber;
    private String impression;
    private Integer version;
    private String reportUrl;
    private Long signedBy;
    private LocalDateTime releasedAt;
    private String tenantId;
}
