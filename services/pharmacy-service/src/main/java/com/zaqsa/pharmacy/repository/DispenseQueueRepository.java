package com.zaqsa.pharmacy.repository;

import com.zaqsa.pharmacy.entity.DispenseQueueItem;
import com.zaqsa.pharmacy.entity.DispenseQueueStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DispenseQueueRepository extends JpaRepository<DispenseQueueItem, Long> {

    Optional<DispenseQueueItem> findByMedicationOrderIdAndTenantId(Long medicationOrderId, Long tenantId);

    Page<DispenseQueueItem> findByTenantIdAndStatusOrderByIsStatDescQueuedAtAsc(
            Long tenantId, DispenseQueueStatus status, Pageable pageable);

    boolean existsByMedicationOrderId(Long medicationOrderId);
}
