package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.PayerType;
import jakarta.validation.constraints.*;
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
public class PostChargeRequest {

    @NotNull(message = "branchId is required")
    private UUID branchId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    @NotNull(message = "patientId is required")
    private UUID patientId;

    @NotBlank(message = "serviceCode is required")
    private String serviceCode;

    @NotBlank(message = "category is required")
    private String category;

    @Builder.Default
    private PayerType payerType = PayerType.SELF_PAY;

    @NotNull(message = "quantity is required")
    @Min(value = 1, message = "quantity must be at least 1")
    @Builder.Default
    private Integer quantity = 1;

    @DecimalMin(value = "0.00", message = "discountPercent cannot be negative")
    @DecimalMax(value = "100.00", message = "discountPercent cannot exceed 100")
    @Builder.Default
    private BigDecimal discountPercent = BigDecimal.ZERO;

    private UUID discountApprovedBy;

    private String discountReason;

    @NotNull(message = "postedBy is required")
    private UUID postedBy;
}
