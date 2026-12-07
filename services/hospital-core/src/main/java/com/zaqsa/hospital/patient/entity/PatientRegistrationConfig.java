package com.zaqsa.hospital.patient.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "patient_registration_configs",
    indexes = {
        @Index(name = "idx_reg_cfg_tenant", columnList = "tenant_id", unique = true)
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientRegistrationConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "id", updatable = false, nullable = false, length = 36)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64, unique = true)
    private String tenantId;

    @Column(name = "allow_estimated_age", nullable = false)
    @Builder.Default
    private boolean allowEstimatedAge = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_age_unit", nullable = false, length = 20)
    @Builder.Default
    private Patient.EstimatedAgeUnit defaultAgeUnit = Patient.EstimatedAgeUnit.YEARS;

    @Enumerated(EnumType.STRING)
    @Column(name = "address_mode", nullable = false, length = 20)
    @Builder.Default
    private AddressMode addressMode = AddressMode.OPTIONAL;

    @Column(name = "default_country", length = 100)
    @Builder.Default
    private String defaultCountry = "India";

    @Column(name = "supported_languages", length = 500)
    @Builder.Default
    private String supportedLanguages = "English,Hindi,Marathi,Tamil,Telugu,Bengali,Kannada,Malayalam,Urdu";

    @Column(name = "default_language", length = 50)
    @Builder.Default
    private String defaultLanguage = "English";

    @Column(name = "require_photo_consent", nullable = false)
    @Builder.Default
    private boolean requirePhotoConsent = true;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    public enum AddressMode {
        OPTIONAL,
        CITY_ONLY,
        REQUIRED
    }
}
