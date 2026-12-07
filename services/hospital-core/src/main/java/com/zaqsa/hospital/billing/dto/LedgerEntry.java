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
public class LedgerEntry {
    private UUID paymentId;
    private UUID invoiceId;
    private UUID patientId;
    private String entryType; // CREDIT or DEBIT_REFUND
    private BigDecimal amount;
    private PaymentMethod paymentMethod;
    private PaymentStatus status;
    private String idempotencyKey;
    private UUID parentPaymentId;
    private String referenceNumber;
    private String notes;
    private UUID receivedBy;
    private LocalDateTime recordedAt;
}
