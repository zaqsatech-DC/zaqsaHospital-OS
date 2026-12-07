package com.zaqsa.hospital.radiology.dto;

import com.zaqsa.hospital.radiology.entity.Modality;
import com.zaqsa.hospital.radiology.entity.RadiologyOrderStatus;
import com.zaqsa.hospital.radiology.entity.RadiologyPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyOrderDto {

    private Long id;
    private String uuid;
    private Long encounterId;
    private Long patientId;
    private Modality modality;
    private String studyDescription;
    private String indication;
    private RadiologyPriority priority;
    private RadiologyOrderStatus status;
    private String accessionNumber;
    private LocalDateTime scheduledAt;
    private LocalDateTime acquiredAt;
    private Long orderedBy;
    private LocalDateTime orderedAt;
    private Long radiologistId;
    private String contraindications;
}
