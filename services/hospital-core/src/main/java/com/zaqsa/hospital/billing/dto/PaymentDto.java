package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.PaymentMethod;
import com.zaqsa.hospital.billing.entity.PaymentStatus;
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
public class PaymentDto {
    private UUID id;
    private UUID tenantId;
    private UUID branchId;
    private UUID invoiceId;
    private UUID patientId;
    private String idempotencyKey;
    private BigDecimal amount;
    private PaymentMethod paymentMethod;
    private PaymentStatus status;
    private boolean refund;
    private UUID parentPaymentId;
    private String referenceNumber;
    private String notes;
    private UUID receivedBy;
    private LocalDateTime createdAt;
}
