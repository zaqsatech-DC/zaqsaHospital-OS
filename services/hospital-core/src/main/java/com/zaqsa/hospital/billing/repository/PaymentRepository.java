package com.zaqsa.hospital.billing.repository;

import com.zaqsa.hospital.billing.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Payment> findByTenantIdAndIdempotencyKey(UUID tenantId, String idempotencyKey);

    boolean existsByTenantIdAndIdempotencyKey(UUID tenantId, String idempotencyKey);

    List<Payment> findByTenantIdAndInvoiceIdOrderByCreatedAtAsc(UUID tenantId, UUID invoiceId);

    List<Payment> findByTenantIdAndParentPaymentId(UUID tenantId, UUID parentPaymentId);

    List<Payment> findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID tenantId, LocalDateTime from, LocalDateTime to);

    List<Payment> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
