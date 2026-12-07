package com.zaqsa.hospital.billing.event;

import com.zaqsa.hospital.billing.entity.InvoiceType;
import com.zaqsa.hospital.billing.entity.PayerType;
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
public class InvoiceIssuedEvent {
    private UUID invoiceId;
    private UUID tenantId;
    private UUID branchId;
    private String invoiceNumber;
    private UUID encounterId;
    private UUID patientId;
    private InvoiceType invoiceType;
    private PayerType payerType;
    private BigDecimal netAmount;
    private String currency;
    private LocalDateTime issuedAt;
}
