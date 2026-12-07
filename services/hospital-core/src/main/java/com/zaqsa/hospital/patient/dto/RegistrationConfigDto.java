package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientRegistrationConfig;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationConfigDto {
    private boolean allowEstimatedAge;
    private Patient.EstimatedAgeUnit defaultAgeUnit;
    private PatientRegistrationConfig.AddressMode addressMode;
    private String defaultCountry;
    private List<String> supportedLanguages;
    private String defaultLanguage;
    private boolean requirePhotoConsent;
}
