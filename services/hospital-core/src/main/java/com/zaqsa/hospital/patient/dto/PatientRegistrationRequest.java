package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.Patient;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientRegistrationRequest {

    @NotBlank(message = "Branch ID is required")
    @Size(max = 64, message = "Branch ID must not exceed 64 characters")
    private String branchId;

    @Size(min = 2, max = 10, message = "Branch code must be 2-10 characters")
    @Pattern(regexp = "^$|^[A-Z0-9]{2,10}$", message = "Branch code must be uppercase alphanumeric")
    private String branchCode;

    private boolean temporaryEmergency;

    @Size(max = 64)
    private String temporaryIdentifier;

    @Size(max = 100, message = "First name must not exceed 100 characters")
    private String firstName;

    @Size(max = 100, message = "Middle name must not exceed 100 characters")
    private String middleName;

    @Size(max = 100, message = "Last name must not exceed 100 characters")
    private String lastName;

    @PastOrPresent(message = "Date of birth cannot be in the future")
    private LocalDate dateOfBirth;

    private boolean ageEstimated;

    @Min(value = 0, message = "Estimated age cannot be negative")
    @Max(value = 150, message = "Estimated age is out of clinical range")
    private Integer estimatedAge;

    private Patient.EstimatedAgeUnit estimatedAgeUnit;

    @NotNull(message = "Sex / Gender is required")
    private Patient.Gender gender;

    @Size(max = 10)
    @Pattern(regexp = "^$|^(A|B|AB|O)[+-]$", message = "Blood group must be a valid ABO/Rh type (e.g. O+, AB-)")
    private String bloodGroup;

    private boolean bloodGroupVerified;

    private Patient.AllergyStatus allergyStatus;

    @Pattern(regexp = "^$|^\\+?[1-9]\\d{6,14}$", message = "Phone number must be a valid E.164 or local number")
    private String phone;

    private boolean phoneUnavailable;

    @Size(max = 120)
    private String phoneUnavailableReason;

    @Pattern(regexp = "^$|^\\+?[1-9]\\d{6,14}$", message = "Alternate phone must be valid")
    private String alternatePhone;

    @Email(message = "Email must be valid")
    @Size(max = 150)
    private String email;

    @Size(max = 255)
    private String addressLine1;

    @Size(max = 255)
    private String addressLine2;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String state;

    @Size(max = 20)
    private String postalCode;

    @Size(max = 100)
    private String country;

    @Size(max = 30)
    private String maritalStatus;

    @Size(max = 100)
    private String occupation;

    @Size(max = 80)
    private String nationality;

    @Size(max = 50)
    private String preferredLanguage;

    @Size(max = 50)
    private String nationalIdType;

    @Size(max = 64)
    private String nationalIdNumber;

    @Size(max = 32)
    private String abhaNumber;

    @Size(max = 100)
    private String abhaAddress;

    private boolean abhaVerified;

    @Size(max = 150)
    private String guardianName;

    @Size(max = 50)
    private String guardianRelation;

    @Pattern(regexp = "^$|^\\+?[1-9]\\d{6,14}$", message = "Guardian phone must be valid")
    private String guardianPhone;

    @Size(max = 150)
    private String emergencyContactName;

    @Pattern(regexp = "^$|^\\+?[1-9]\\d{6,14}$", message = "Emergency contact phone must be valid")
    private String emergencyContactPhone;

    @Size(max = 50)
    private String emergencyContactRelation;

    @Size(max = 150)
    private String insuranceProvider;

    @Size(max = 80)
    private String insurancePolicyNumber;

    @Size(max = 80)
    private String insuranceGroupNumber;

    private LocalDate insuranceValidUntil;

    private boolean vip;

    private boolean bypassDuplicateCheck;

    @Valid
    private List<AllergyDto> initialAllergies;

    @Valid
    private List<ConsentDto> initialConsents;
}
