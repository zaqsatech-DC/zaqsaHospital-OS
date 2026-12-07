package com.zaqsa.hospital.emr.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "encounters",
    indexes = {
        @Index(name = "idx_encounters_tenant_patient", columnList = "tenant_id, patient_id"),
        @Index(name = "idx_encounters_tenant_status", columnList = "tenant_id, status"),
        @Index(name = "idx_encounters_doctor", columnList = "tenant_id, attending_doctor_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Encounter {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    /**
     * Nullable for EMERGENCY encounters opened without prior patient demographics.
     */
    @Column(name = "patient_id")
    private UUID patientId;

    @Column(name = "temporary_patient_ref", length = 100)
    private String temporaryPatientRef;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Column(name = "department_id", nullable = false, length = 64)
    private String departmentId;

    @Column(name = "attending_doctor_id", nullable = false)
    private UUID attendingDoctorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "encounter_type", nullable = false, length = 32)
    private EncounterType encounterType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private EncounterStatus status;

    @Column(name = "chief_complaint", length = 1000)
    private String chiefComplaint;

    @Column(name = "triage_level", length = 32)
    private String triageLevel;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closed_by")
    private UUID closedBy;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
