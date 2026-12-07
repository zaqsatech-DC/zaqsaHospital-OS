package com.zaqsa.hospital.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "insurance_payers",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_payer_tenant_code", columnNames = {"tenant_id", "payer_code"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsurancePayer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "payer_code", nullable = false, length = 64)
    private String payerCode;

    @Column(name = "payer_name", nullable = false, length = 255)
    private String payerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "payer_type", nullable = false, length = 32)
    @Builder.Default
    private PayerType payerType = PayerType.INSURANCE;

    @Column(name = "contact_email", length = 255)
    private String contactEmail;

    @Column(name = "contact_phone", length = 32)
    private String contactPhone;

    @Column(name = "tpa_name", length = 255)
    private String tpaName;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
