package com.zaqsa.hospital.patient.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "patient_consents",
    indexes = {
        @Index(name = "idx_consents_tenant_patient", columnList = "tenant_id, patient_id"),
        @Index(name = "idx_consents_type_status", columnList = "tenant_id, consent_type, status")
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientConsent {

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
    @Column(name = "consent_type", nullable = false, length = 50)
    private ConsentType consentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private ConsentStatus status = ConsentStatus.GRANTED;

    @Column(name = "purpose", length = 255)
    private String purpose;

    @Column(name = "policy_version", length = 30)
    private String policyVersion;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revocation_reason", length = 255)
    private String revocationReason;

    @Column(name = "signed_by", length = 150)
    private String signedBy;

    @Column(name = "witness_name", length = 150)
    private String witnessName;

    @Column(name = "document_url", length = 500)
    private String documentUrl;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum ConsentType {
        GENERAL_TREATMENT,
        SURGICAL_PROCEDURE,
        ANESTHESIA,
        DATA_SHARING_ABDM,
        TELEMEDICINE,
        PATIENT_PHOTO,
        DOCUMENT_STORAGE,
        RESEARCH,
        MARKETING,
        ORGAN_DONATION
    }

    public enum ConsentStatus {
        GRANTED, REVOKED, EXPIRED, PENDING
    }
}
