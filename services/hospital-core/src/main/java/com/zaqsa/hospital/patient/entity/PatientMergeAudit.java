package com.zaqsa.hospital.patient.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "patient_merge_audits",
    indexes = {
        @Index(name = "idx_merge_tenant_target", columnList = "tenant_id, target_patient_id")
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientMergeAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "id", updatable = false, nullable = false, length = 36)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "source_patient_id", nullable = false, length = 36)
    private UUID sourcePatientId;

    @Column(name = "source_uhid", nullable = false, length = 32)
    private String sourceUhid;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "target_patient_id", nullable = false, length = 36)
    private UUID targetPatientId;

    @Column(name = "target_uhid", nullable = false, length = 32)
    private String targetUhid;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "merged_by", length = 100)
    private String mergedBy;

    @Column(name = "transferred_allergies", nullable = false)
    private int transferredAllergies;

    @Column(name = "transferred_consents", nullable = false)
    private int transferredConsents;

    @Column(name = "transferred_documents", nullable = false)
    private int transferredDocuments;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
