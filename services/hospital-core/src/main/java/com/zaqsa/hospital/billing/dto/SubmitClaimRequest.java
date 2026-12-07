package com.zaqsa.hospital.billing.dto;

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
public class SubmitClaimRequest {

    @NotNull(message = "branchId is required")
    private UUID branchId;

    @NotNull(message = "invoiceId is required")
    private UUID invoiceId;

    @NotNull(message = "patientId is required")
    private UUID patientId;

    @NotNull(message = "payerId is required")
    private UUID payerId;

    @NotBlank(message = "policyNumber is required")
    private String policyNumber;

    @NotNull(message = "claimedAmount is required")
    @DecimalMin(value = "0.01", message = "claimedAmount must be greater than zero")
    private BigDecimal claimedAmount;

    @NotNull(message = "createdBy is required")
    private UUID createdBy;
}
