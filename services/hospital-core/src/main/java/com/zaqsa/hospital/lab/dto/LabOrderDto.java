package com.zaqsa.hospital.lab.dto;

import com.zaqsa.hospital.lab.entity.LabOrderStatus;
import com.zaqsa.hospital.lab.entity.LabPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabOrderDto {
    private Long id;
    private String uuid;
    private Long tenantId;
    private Long encounterId;
    private Long patientId;
    private Long testId;
    private String testCode;
    private String testName;
    private String department;
    private LabPriority priority;
    private LabOrderStatus status;
    private Long orderedBy;
    private LocalDateTime orderedAt;
    private LocalDateTime collectionTime;
    private String barcode;
    private String specimen;
    private String clinicalInfo;
    private List<LabResultDto> results;
}
