package com.zaqsa.hospital.patient.mapper;

import com.zaqsa.hospital.patient.dto.*;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientAllergy;
import com.zaqsa.hospital.patient.entity.PatientConsent;
import com.zaqsa.hospital.patient.entity.PatientDocument;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
    componentModel = "spring",
    nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface PatientMapper {

    PatientDto toDto(Patient patient);

    PatientSearchResponse toSearchResponse(Patient patient);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "uhid", ignore = true)
    @Mapping(target = "allergies", ignore = true)
    @Mapping(target = "consents", ignore = true)
    @Mapping(target = "proxies", ignore = true)
    @Mapping(target = "documents", ignore = true)
    @Mapping(target = "bloodGroupVerifiedBy", ignore = true)
    @Mapping(target = "bloodGroupVerifiedAt", ignore = true)
    @Mapping(target = "deceased", ignore = true)
    @Mapping(target = "deceasedAt", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "mergedIntoPatientId", ignore = true)
    @Mapping(target = "mergedAt", ignore = true)
    @Mapping(target = "mergedBy", ignore = true)
    @Mapping(target = "photoUrl", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "version", ignore = true)
    Patient toEntity(PatientRegistrationRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "uhid", ignore = true)
    @Mapping(target = "allergies", ignore = true)
    @Mapping(target = "consents", ignore = true)
    @Mapping(target = "proxies", ignore = true)
    @Mapping(target = "documents", ignore = true)
    @Mapping(target = "bloodGroupVerifiedBy", ignore = true)
    @Mapping(target = "bloodGroupVerifiedAt", ignore = true)
    @Mapping(target = "photoUrl", ignore = true)
    @Mapping(target = "deceased", ignore = true)
    @Mapping(target = "deceasedAt", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "mergedIntoPatientId", ignore = true)
    @Mapping(target = "mergedAt", ignore = true)
    @Mapping(target = "mergedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateDemographics(PatientRegistrationRequest request, @MappingTarget Patient patient);

    @Mapping(target = "patientId", source = "patient.id")
    AllergyDto toAllergyDto(PatientAllergy allergy);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "patient", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    PatientAllergy toAllergyEntity(AllergyDto dto);

    @Mapping(target = "patientId", source = "patient.id")
    ConsentDto toConsentDto(PatientConsent consent);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "patient", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    PatientConsent toConsentEntity(ConsentDto dto);

    @Mapping(target = "patientId", source = "patient.id")
    PatientDocumentDto toDocumentDto(PatientDocument doc);
}
