package com.zaqsa.pharmacy.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MedicationOrderCreatedEvent {

    private String eventType;
    private Long tenantId;
    private Long medicationOrderId;
    private Long patientId;
    private Long encounterId;
    private Long drugId;
    private String drugCode;
    private String drugName;
    private String dose;
    private String frequency;
    private Integer quantity;
    private Boolean isStat;
    private Boolean isNarcotic;
    private Long orderedBy;
}
