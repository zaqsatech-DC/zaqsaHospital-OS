package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.Patient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientSearchResponse {

    private UUID id;
    private String uhid;
    private String branchId;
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
    private Patient.AllergyStatus allergyStatus;
    private String phone;
    private boolean phoneUnavailable;
    private String email;
    private String city;
    private String abhaNumber;
    private String preferredLanguage;
    private String photoUrl;
    private Patient.PatientStatus status;
    private boolean vip;
}
