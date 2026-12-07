package com.zaqsa.hospital.shared.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Shared medication order creation event bridged across EMR (producer) and Pharmacy (consumer),
 * supporting both in-process Spring events and external RabbitMQ messages.
 */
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
