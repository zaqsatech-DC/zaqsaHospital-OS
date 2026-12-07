package com.zaqsa.hospital.billing.repository;

import com.zaqsa.hospital.billing.entity.PayerType;
import com.zaqsa.hospital.billing.entity.Tariff;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TariffRepository extends JpaRepository<Tariff, UUID> {

    Optional<Tariff> findByTenantIdAndServiceCodeAndCategoryAndPayerTypeAndActiveTrue(
            UUID tenantId, String serviceCode, String category, PayerType payerType);

    Optional<Tariff> findFirstByTenantIdAndServiceCodeAndCategoryAndActiveTrue(
            UUID tenantId, String serviceCode, String category);

    List<Tariff> findByTenantIdAndCategoryAndActiveTrue(UUID tenantId, String category);
}
