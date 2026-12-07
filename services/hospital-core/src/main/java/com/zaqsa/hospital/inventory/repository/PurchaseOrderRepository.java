package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByTenantIdOrderByPoDateDesc(Long tenantId);

    Optional<PurchaseOrder> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsByTenantIdAndPoNumber(Long tenantId, String poNumber);
}
