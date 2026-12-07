package com.zaqsa.hospital.pharmacy.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargePostedEvent {

    private String eventType;
    private Long tenantId;
    private Long patientId;
    private Long encounterId;
    private Long dispenseId;
    private Long medicationOrderId;
    private String serviceCode;
    private String description;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalAmount;
    private Long postedBy;
    private Instant postedAt;
}
