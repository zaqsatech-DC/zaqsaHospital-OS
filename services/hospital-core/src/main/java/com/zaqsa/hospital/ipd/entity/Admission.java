package com.zaqsa.hospital.ipd.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admissions", indexes = {
        @Index(name = "idx_admissions_tenant_status", columnList = "tenant_id, status"),
        @Index(name = "idx_admissions_patient", columnList = "tenant_id, patient_id"),
        @Index(name = "idx_admissions_number", columnList = "tenant_id, admission_number", unique = true)
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Admission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "admission_number", nullable = false, length = 64)
    private String admissionNumber;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "patient_uhid", length = 64)
    private String patientUhid;

    @Column(name = "encounter_id")
    private UUID encounterId;

    @Column(name = "attending_doctor_id", nullable = false)
    private UUID attendingDoctorId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bed_id", nullable = false)
    private Bed currentBed;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ward_id", nullable = false)
    private Ward currentWard;

    @Enumerated(EnumType.STRING)
    @Column(name = "admission_type", nullable = false, length = 32)
    private AdmissionType admissionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private AdmissionStatus status = AdmissionStatus.ADMITTED;

    @Column(name = "chief_complaint", columnDefinition = "TEXT")
    private String chiefComplaint;

    @Column(name = "provisional_diagnosis", columnDefinition = "TEXT")
    private String provisionalDiagnosis;

    @Column(name = "admitted_at", nullable = false)
    private Instant admittedAt;

    @Column(name = "expected_discharge_at")
    private Instant expectedDischargeAt;

    @Column(name = "discharged_at")
    private Instant dischargedAt;

    @Column(name = "discharge_summary", columnDefinition = "TEXT")
    private String dischargeSummary;

    @Column(name = "discharge_disposition", length = 64)
    private String dischargeDisposition;

    @Column(name = "discharged_by", length = 64)
    private String dischargedBy;

    @Column(name = "admitted_by", length = 64)
    private String admittedBy;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
