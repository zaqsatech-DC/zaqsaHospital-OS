package com.zaqsa.hospital.emr.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "medication_orders",
    indexes = {
        @Index(name = "idx_med_orders_tenant_encounter", columnList = "tenant_id, encounter_id"),
        @Index(name = "idx_med_orders_status", columnList = "tenant_id, status")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicationOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "encounter_id", nullable = false)
    private UUID encounterId;

    @Column(name = "patient_id")
    private UUID patientId;

    @Column(name = "drug_name", nullable = false, length = 255)
    private String drugName;

    @Column(name = "generic_name", length = 255)
    private String genericName;

    @Column(name = "rxnorm_code", length = 64)
    private String rxnormCode;

    @Column(name = "dose", nullable = false, precision = 10, scale = 3)
    private BigDecimal dose;

    @Column(name = "dose_unit", nullable = false, length = 32)
    private String doseUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "route", nullable = false, length = 32)
    private DrugRoute route;

    @Column(name = "frequency", nullable = false, length = 64)
    private String frequency;

    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "instructions", length = 1000)
    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private MedStatus status;

    @Column(name = "ordered_by", nullable = false)
    private UUID orderedBy;

    @Column(name = "ordered_at", nullable = false)
    private Instant orderedAt;

    @Column(name = "start_date")
    private Instant startDate;

    @Column(name = "end_date")
    private Instant endDate;

    @Column(name = "held_by")
    private UUID heldBy;

    @Column(name = "held_at")
    private Instant heldAt;

    @Column(name = "hold_reason", length = 500)
    private String holdReason;

    @Column(name = "discontinued_by")
    private UUID discontinuedBy;

    @Column(name = "discontinued_at")
    private Instant discontinuedAt;

    @Column(name = "discontinue_reason", length = 500)
    private String discontinueReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
