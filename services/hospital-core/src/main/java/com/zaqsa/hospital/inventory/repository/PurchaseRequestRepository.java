package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.PurchaseRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseRequestRepository extends JpaRepository<PurchaseRequest, Long> {

    List<PurchaseRequest> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<PurchaseRequest> findByTenantIdAndBranchIdOrderByCreatedAtDesc(Long tenantId, Long branchId);

    List<PurchaseRequest> findByTenantIdAndStatusOrderByCreatedAtDesc(Long tenantId, PurchaseRequest.Status status);

    Optional<PurchaseRequest> findByIdAndTenantId(Long id, Long tenantId);
}
