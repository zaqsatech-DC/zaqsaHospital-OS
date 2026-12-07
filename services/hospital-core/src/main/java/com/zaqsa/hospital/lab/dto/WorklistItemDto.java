package com.zaqsa.hospital.lab.dto;

import com.zaqsa.hospital.lab.entity.LabOrderStatus;
import com.zaqsa.hospital.lab.entity.LabPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorklistItemDto {
    private Long orderId;
    private String orderUuid;
    private Long patientId;
    private Long encounterId;
    private String testCode;
    private String testName;
    private String department;
    private LabPriority priority;
    private LabOrderStatus status;
    private String barcode;
    private String specimen;
    private LocalDateTime orderedAt;
    private LocalDateTime collectionTime;
    private Integer tatHours;
}
