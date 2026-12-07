package com.zaqsa.hospital.billing.repository;

import com.zaqsa.hospital.billing.entity.EncounterCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EncounterChargeRepository extends JpaRepository<EncounterCharge, UUID> {

    List<EncounterCharge> findByTenantIdAndEncounterIdOrderByCreatedAtAsc(UUID tenantId, UUID encounterId);

    List<EncounterCharge> findByTenantIdAndEncounterIdAndBilledFalse(UUID tenantId, UUID encounterId);

    List<EncounterCharge> findByTenantIdAndInvoiceId(UUID tenantId, UUID invoiceId);
}
