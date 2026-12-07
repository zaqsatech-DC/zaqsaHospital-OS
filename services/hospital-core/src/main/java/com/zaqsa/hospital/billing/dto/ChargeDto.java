package com.zaqsa.hospital.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargeDto {
    private UUID id;
    private UUID encounterId;
    private UUID patientId;
    private UUID invoiceId;
    private String serviceCode;
    private String serviceName;
    private String category;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountPercent;
    private BigDecimal discountAmount;
    private UUID discountApprovedBy;
    private String discountReason;
    private BigDecimal taxAmount;
    private BigDecimal netAmount;
    private boolean billed;
    private LocalDateTime createdAt;
}
