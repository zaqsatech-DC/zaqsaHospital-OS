package com.zaqsa.hospital.pharmacy.dto;

import com.zaqsa.hospital.pharmacy.entity.DispenseQueueStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispenseQueueItemDto {

    private Long id;
    private Long medicationOrderId;
    private Long patientId;
    private Long encounterId;
    private Long drugId;
    private String drugCode;
    private String drugName;
    private String dose;
    private String frequency;
    private Integer requestedQuantity;
    private Boolean isStat;
    private Boolean isNarcotic;
    private Long orderedBy;
    private DispenseQueueStatus status;
    private LocalDateTime queuedAt;
    private LocalDateTime dispensedAt;
}
