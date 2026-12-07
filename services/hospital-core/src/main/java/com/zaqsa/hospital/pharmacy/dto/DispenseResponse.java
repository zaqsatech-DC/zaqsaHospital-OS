package com.zaqsa.hospital.pharmacy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispenseResponse {

    private Long dispenseId;
    private String uuid;
    private Long orderId;
    private Long stockItemId;
    private String batchNumber;
    private Long patientId;
    private Long encounterId;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalAmount;
    private Long dispensedBy;
    private LocalDateTime dispensedAt;
    private Boolean chargePosted;
}
