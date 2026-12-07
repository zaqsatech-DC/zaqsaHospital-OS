package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.InvoiceType;
import com.zaqsa.hospital.billing.entity.PayerType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateInvoiceRequest {

    @NotNull(message = "branchId is required")
    private UUID branchId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    @NotNull(message = "patientId is required")
    private UUID patientId;

    @NotNull(message = "invoiceType is required")
    private InvoiceType invoiceType;

    @Builder.Default
    private PayerType payerType = PayerType.SELF_PAY;

    private List<UUID> chargeIds;

    private LocalDateTime dueAt;

    @NotNull(message = "createdBy is required")
    private UUID createdBy;
}
