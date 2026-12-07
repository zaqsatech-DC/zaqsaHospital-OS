package com.zaqsa.hospital.pharmacy.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "pharmacy_dispense_queue",
    indexes = {
        @Index(name = "idx_queue_tenant_status", columnList = "tenant_id, status"),
        @Index(name = "idx_queue_order", columnList = "medication_order_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DispenseQueueItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "medication_order_id", nullable = false, unique = true)
    private Long medicationOrderId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "encounter_id", nullable = false)
    private Long encounterId;

    @Column(name = "drug_id")
    private Long drugId;

    @Column(name = "drug_code", length = 50)
    private String drugCode;

    @Column(name = "drug_name", nullable = false, length = 255)
    private String drugName;

    @Column(length = 100)
    private String dose;

    @Column(length = 100)
    private String frequency;

    @Column(name = "requested_quantity")
    private Integer requestedQuantity;

    @Column(name = "is_stat", nullable = false)
    @Builder.Default
    private Boolean isStat = false;

    @Column(name = "is_narcotic", nullable = false)
    @Builder.Default
    private Boolean isNarcotic = false;

    @Column(name = "ordered_by")
    private Long orderedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private DispenseQueueStatus status = DispenseQueueStatus.PENDING;

    @Column(name = "queued_at", nullable = false, updatable = false)
    private LocalDateTime queuedAt;

    @Column(name = "dispensed_at")
    private LocalDateTime dispensedAt;

    @PrePersist
    protected void onCreate() {
        if (this.queuedAt == null) {
            this.queuedAt = LocalDateTime.now();
        }
    }
}
