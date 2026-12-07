package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.Patient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientDto {

    private UUID id;
    private String tenantId;
    private String branchId;
    private String uhid;
    private boolean temporaryEmergency;
    private String temporaryIdentifier;
    private String firstName;
    private String middleName;
    private String lastName;
    private LocalDate dateOfBirth;
    private boolean ageEstimated;
    private Integer estimatedAge;
    private Patient.EstimatedAgeUnit estimatedAgeUnit;
    private Patient.Gender gender;
    private String bloodGroup;
    private boolean bloodGroupVerified;
    private String bloodGroupVerifiedBy;
    private Instant bloodGroupVerifiedAt;
    private Patient.AllergyStatus allergyStatus;
    private String phone;
    private boolean phoneUnavailable;
    private String phoneUnavailableReason;
    private String alternatePhone;
    private String email;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String maritalStatus;
    private String occupation;
    private String nationality;
    private String preferredLanguage;
    private String nationalIdType;
    private String nationalIdNumber;
    private String abhaNumber;
    private String abhaAddress;
    private boolean abhaVerified;
    private String guardianName;
    private String guardianRelation;
    private String guardianPhone;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelation;
    private String insuranceProvider;
    private String insurancePolicyNumber;
    private String insuranceGroupNumber;
    private LocalDate insuranceValidUntil;
    private String photoUrl;
    private boolean vip;
    private boolean deceased;
    private Instant deceasedAt;
    private Patient.PatientStatus status;
    private UUID mergedIntoPatientId;
    private Instant mergedAt;
    private String mergedBy;
    private List<AllergyDto> allergies;
    private List<ConsentDto> consents;
    private List<PatientDocumentDto> documents;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}
