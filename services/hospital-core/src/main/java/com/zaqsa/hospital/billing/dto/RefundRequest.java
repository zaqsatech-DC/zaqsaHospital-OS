package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundRequest {

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    @NotNull(message = "refundAmount is required")
    @DecimalMin(value = "0.01", message = "refundAmount must be greater than zero")
    private BigDecimal refundAmount;

    @NotNull(message = "refundMethod is required")
    private PaymentMethod refundMethod;

    @NotBlank(message = "reason is required")
    private String reason;

    private String referenceNumber;

    @NotNull(message = "processedBy is required")
    private UUID processedBy;
}
