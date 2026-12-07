package com.zaqsa.hospital.patient.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
    name = "patient_allergies",
    indexes = {
        @Index(name = "idx_allergies_tenant_patient", columnList = "tenant_id, patient_id")
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientAllergy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "id", updatable = false, nullable = false, length = 36)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Enumerated(EnumType.STRING)
    @Column(name = "allergen_type", nullable = false, length = 30)
    private AllergenType allergenType;

    @Column(name = "allergen_name", nullable = false, length = 150)
    private String allergenName;

    @Column(name = "allergen_code", length = 50)
    private String allergenCode;

    @Column(name = "reaction", length = 255)
    private String reaction;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    @Builder.Default
    private VerificationStatus verificationStatus = VerificationStatus.CONFIRMED;

    @Column(name = "onset_date")
    private LocalDate onsetDate;

    @Column(name = "recorded_by", length = 64)
    private String recordedBy;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum AllergenType {
        DRUG, FOOD, ENVIRONMENT, LATEX, OTHER
    }

    public enum Severity {
        MILD, MODERATE, SEVERE, LIFE_THREATENING
    }

    public enum VerificationStatus {
        SUSPECTED, CONFIRMED, REFUTED, RESOLVED
    }
}
