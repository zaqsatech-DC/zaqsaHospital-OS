package com.zaqsa.hospital.ipd.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "beds", indexes = {
        @Index(name = "idx_beds_tenant_status", columnList = "tenant_id, status"),
        @Index(name = "idx_beds_ward_status", columnList = "ward_id, status"),
        @Index(name = "idx_beds_number_ward", columnList = "ward_id, bed_number", unique = true)
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Bed {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ward_id", nullable = false)
    private Ward ward;

    @Column(name = "bed_number", nullable = false, length = 32)
    private String bedNumber;

    @Column(name = "room_number", length = 32)
    private String roomNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "bed_type", nullable = false, length = 32)
    private BedType bedType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private BedStatus status = BedStatus.AVAILABLE;

    @Column(name = "daily_rate", precision = 12, scale = 2)
    private BigDecimal dailyRate;

    @Column(name = "has_oxygen", nullable = false)
    @Builder.Default
    private Boolean hasOxygen = false;

    @Column(name = "has_ventilator", nullable = false)
    @Builder.Default
    private Boolean hasVentilator = false;

    @Column(name = "has_monitor", nullable = false)
    @Builder.Default
    private Boolean hasMonitor = false;

    @Column(name = "is_isolation", nullable = false)
    @Builder.Default
    private Boolean isIsolation = false;

    @Column(name = "current_patient_id")
    private UUID currentPatientId;

    @Column(name = "current_admission_id")
    private UUID currentAdmissionId;

    @Column(name = "reserved_until")
    private Instant reservedUntil;

    @Column(name = "reserved_by", length = 64)
    private String reservedBy;

    @Column(name = "last_cleaned_at")
    private Instant lastCleanedAt;

    @Column(name = "cleaning_verified_by", length = 64)
    private String cleaningVerifiedBy;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Version
    @Column(name = "version")
    private Long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
