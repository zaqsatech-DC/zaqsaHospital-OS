package com.zaqsa.hospital.emr.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "diagnoses",
    indexes = {
        @Index(name = "idx_diagnoses_tenant_encounter", columnList = "tenant_id, encounter_id"),
        @Index(name = "idx_diagnoses_icd10", columnList = "icd10_code")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Diagnosis {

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

    @Column(name = "icd10_code", nullable = false, length = 20)
    private String icd10Code;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "diagnosis_type", nullable = false, length = 32)
    private String diagnosisType; // PROVISIONAL, DIFFERENTIAL, CONFIRMED, RULED_OUT

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary;

    @Column(name = "diagnosed_by", nullable = false)
    private UUID diagnosedBy;

    @Column(name = "diagnosed_at", nullable = false)
    private Instant diagnosedAt;

    @Column(name = "notes", length = 1000)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
