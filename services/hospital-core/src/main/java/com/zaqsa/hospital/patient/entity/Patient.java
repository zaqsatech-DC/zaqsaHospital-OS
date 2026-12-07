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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
    name = "patients",
    indexes = {
        @Index(name = "idx_patients_tenant_uhid", columnList = "tenant_id, uhid", unique = true),
        @Index(name = "idx_patients_tenant_phone", columnList = "tenant_id, phone"),
        @Index(name = "idx_patients_tenant_name", columnList = "tenant_id, last_name, first_name"),
        @Index(name = "idx_patients_tenant_abha", columnList = "tenant_id, abha_number")
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "id", updatable = false, nullable = false, length = 36)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "uhid", nullable = false, length = 32)
    private String uhid;

    @Column(name = "is_temporary_emergency", nullable = false)
    @Builder.Default
    private boolean temporaryEmergency = false;

    @Column(name = "temporary_identifier", length = 64)
    private String temporaryIdentifier;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "middle_name", length = 100)
    private String middleName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "is_age_estimated", nullable = false)
    @Builder.Default
    private boolean ageEstimated = false;

    @Column(name = "estimated_age")
    private Integer estimatedAge;

    @Enumerated(EnumType.STRING)
    @Column(name = "estimated_age_unit", length = 20)
    private EstimatedAgeUnit estimatedAgeUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 20)
    private Gender gender;

    @Column(name = "blood_group", length = 10)
    private String bloodGroup;

    @Column(name = "is_blood_group_verified", nullable = false)
    @Builder.Default
    private boolean bloodGroupVerified = false;

    @Column(name = "blood_group_verified_by", length = 100)
    private String bloodGroupVerifiedBy;

    @Column(name = "blood_group_verified_at")
    private Instant bloodGroupVerifiedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "allergy_status", nullable = false, length = 20)
    @Builder.Default
    private AllergyStatus allergyStatus = AllergyStatus.UNKNOWN;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "is_phone_unavailable", nullable = false)
    @Builder.Default
    private boolean phoneUnavailable = false;

    @Column(name = "phone_unavailable_reason", length = 120)
    private String phoneUnavailableReason;

    @Column(name = "alternate_phone", length = 20)
    private String alternatePhone;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "address_line1", length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "country", length = 100)
    @Builder.Default
    private String country = "India";

    @Column(name = "marital_status", length = 30)
    private String maritalStatus;

    @Column(name = "occupation", length = 100)
    private String occupation;

    @Column(name = "nationality", length = 80)
    private String nationality;

    @Column(name = "preferred_language", length = 50)
    private String preferredLanguage;

    @Column(name = "national_id_type", length = 50)
    private String nationalIdType;

    @Column(name = "national_id_number", length = 64)
    private String nationalIdNumber;

    @Column(name = "abha_number", length = 32)
    private String abhaNumber;

    @Column(name = "abha_address", length = 100)
    private String abhaAddress;

    @Column(name = "is_abha_verified", nullable = false)
    @Builder.Default
    private boolean abhaVerified = false;

    @Column(name = "guardian_name", length = 150)
    private String guardianName;

    @Column(name = "guardian_relation", length = 50)
    private String guardianRelation;

    @Column(name = "guardian_phone", length = 20)
    private String guardianPhone;

    @Column(name = "emergency_contact_name", length = 150)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 20)
    private String emergencyContactPhone;

    @Column(name = "emergency_contact_relation", length = 50)
    private String emergencyContactRelation;

    @Column(name = "insurance_provider", length = 150)
    private String insuranceProvider;

    @Column(name = "insurance_policy_number", length = 80)
    private String insurancePolicyNumber;

    @Column(name = "insurance_group_number", length = 80)
    private String insuranceGroupNumber;

    @Column(name = "insurance_valid_until")
    private LocalDate insuranceValidUntil;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "is_vip", nullable = false)
    @Builder.Default
    private boolean vip = false;

    @Column(name = "is_deceased", nullable = false)
    @Builder.Default
    private boolean deceased = false;

    @Column(name = "deceased_at")
    private Instant deceasedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private PatientStatus status = PatientStatus.ACTIVE;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "merged_into_patient_id", length = 36)
    private UUID mergedIntoPatientId;

    @Column(name = "merged_at")
    private Instant mergedAt;

    @Column(name = "merged_by", length = 100)
    private String mergedBy;

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PatientAllergy> allergies = new ArrayList<>();

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PatientConsent> consents = new ArrayList<>();

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PatientProxy> proxies = new ArrayList<>();

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PatientDocument> documents = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", length = 64)
    private String createdBy;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Version
    @Column(name = "version")
    private Long version;

    public enum Gender {
        MALE, FEMALE, OTHER, UNKNOWN
    }

    public enum PatientStatus {
        ACTIVE, INACTIVE, MERGED, DECEASED
    }

    public enum EstimatedAgeUnit {
        YEARS, MONTHS, WEEKS, DAYS
    }

    public enum AllergyStatus {
        UNKNOWN, NONE_KNOWN, KNOWN
    }
}
