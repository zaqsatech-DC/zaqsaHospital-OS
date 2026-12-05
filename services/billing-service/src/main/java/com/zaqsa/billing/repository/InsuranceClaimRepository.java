package com.zaqsa.billing.repository;

import com.zaqsa.billing.entity.ClaimStatus;
import com.zaqsa.billing.entity.InsuranceClaim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InsuranceClaimRepository extends JpaRepository<InsuranceClaim, UUID> {

    Optional<InsuranceClaim> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<InsuranceClaim> findByTenantIdAndClaimNumber(UUID tenantId, String claimNumber);

    List<InsuranceClaim> findByTenantIdAndInvoiceId(UUID tenantId, UUID invoiceId);

    List<InsuranceClaim> findByTenantIdAndStatusOrderByCreatedAtDesc(UUID tenantId, ClaimStatus status);
}
