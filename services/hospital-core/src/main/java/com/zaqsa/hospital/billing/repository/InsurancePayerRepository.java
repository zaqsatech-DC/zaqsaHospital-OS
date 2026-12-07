package com.zaqsa.hospital.billing.repository;

import com.zaqsa.hospital.billing.entity.InsurancePayer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InsurancePayerRepository extends JpaRepository<InsurancePayer, UUID> {

    Optional<InsurancePayer> findByIdAndTenantIdAndActiveTrue(UUID id, UUID tenantId);

    Optional<InsurancePayer> findByTenantIdAndPayerCodeAndActiveTrue(UUID tenantId, String payerCode);
}
