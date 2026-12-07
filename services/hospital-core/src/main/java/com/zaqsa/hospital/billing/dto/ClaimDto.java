package com.zaqsa.hospital.billing.dto;

import com.zaqsa.hospital.billing.entity.ClaimStatus;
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
public class ClaimDto {
    private UUID id;
    private UUID tenantId;
    private UUID branchId;
    private String claimNumber;
    private UUID invoiceId;
    private UUID patientId;
    private UUID payerId;
    private String policyNumber;
    private boolean policyVerified;
    private ClaimStatus status;
    private BigDecimal claimedAmount;
    private BigDecimal approvedAmount;
    private BigDecimal settledAmount;
    private String rejectionReason;
    private LocalDateTime submittedAt;
    private LocalDateTime reconciledAt;
}
