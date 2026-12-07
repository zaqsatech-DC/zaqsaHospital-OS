package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.InvoiceStatus;
import com.zaqsa.hospital.billing.entity.InvoiceType;
import com.zaqsa.hospital.billing.entity.PayerType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDto {
    private UUID id;
    private UUID tenantId;
    private UUID branchId;
    private String invoiceNumber;
    private UUID encounterId;
    private UUID patientId;
    private InvoiceType invoiceType;
    private InvoiceStatus status;
    private PayerType payerType;
    private BigDecimal grossAmount;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal netAmount;
    private BigDecimal paidAmount;
    private BigDecimal balanceDue;
    private String currency;
    private boolean clinicalClosed;
    private boolean financialClosed;
    private LocalDateTime issuedAt;
    private LocalDateTime dueAt;
    private LocalDateTime cancelledAt;
    private String cancellationReason;
    private List<ChargeDto> charges;
}
