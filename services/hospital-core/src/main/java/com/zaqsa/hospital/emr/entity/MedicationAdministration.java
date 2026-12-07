package com.zaqsa.hospital.emr.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "medication_administrations",
    indexes = {
        @Index(name = "idx_med_admin_order", columnList = "tenant_id, medication_order_id"),
        @Index(name = "idx_med_admin_scheduled", columnList = "tenant_id, status, scheduled_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicationAdministration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "encounter_id", nullable = false)
    private UUID encounterId;

    @Column(name = "medication_order_id", nullable = false)
    private UUID medicationOrderId;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "administered_at")
    private Instant administeredAt;

    @Column(name = "administered_by")
    private UUID administeredBy;

    @Column(name = "dose_given", precision = 10, scale = 3)
    private BigDecimal doseGiven;

    @Column(name = "dose_unit", length = 32)
    private String doseUnit;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // SCHEDULED, ADMINISTERED, MISSED, REFUSED, HELD

    @Column(name = "escalated", nullable = false)
    private Boolean escalated;

    @Column(name = "escalated_at")
    private Instant escalatedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
