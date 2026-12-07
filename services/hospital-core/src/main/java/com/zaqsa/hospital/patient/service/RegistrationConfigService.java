package com.zaqsa.hospital.patient.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.patient.dto.RegistrationConfigDto;
import com.zaqsa.hospital.patient.entity.Patient;
import com.zaqsa.hospital.patient.entity.PatientRegistrationConfig;
import com.zaqsa.hospital.patient.repository.PatientRegistrationConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RegistrationConfigService {

    private final PatientRegistrationConfigRepository configRepository;

    public PatientRegistrationConfig getOrCreateEntity() {
        String tenantId = TenantContext.requireTenantId();
        return configRepository.findByTenantId(tenantId)
                .orElseGet(() -> configRepository.save(
                        PatientRegistrationConfig.builder()
                                .tenantId(tenantId)
                                .allowEstimatedAge(true)
                                .defaultAgeUnit(Patient.EstimatedAgeUnit.YEARS)
                                .addressMode(PatientRegistrationConfig.AddressMode.OPTIONAL)
                                .defaultCountry("India")
                                .supportedLanguages("English,Hindi,Marathi,Tamil,Telugu,Bengali,Kannada,Malayalam,Urdu")
                                .defaultLanguage("English")
                                .requirePhotoConsent(true)
                                .build()
                ));
    }

    @Transactional(readOnly = true)
    public RegistrationConfigDto getConfig() {
        String tenantId = TenantContext.requireTenantId();
        PatientRegistrationConfig entity = configRepository.findByTenantId(tenantId)
                .orElse(PatientRegistrationConfig.builder().tenantId(tenantId).build());
        return toDto(entity);
    }

    public RegistrationConfigDto updateConfig(RegistrationConfigDto req) {
        PatientRegistrationConfig entity = getOrCreateEntity();
        entity.setAllowEstimatedAge(req.isAllowEstimatedAge());
        if (req.getDefaultAgeUnit() != null) {
            entity.setDefaultAgeUnit(req.getDefaultAgeUnit());
        }
        if (req.getAddressMode() != null) {
            entity.setAddressMode(req.getAddressMode());
        }
        if (req.getDefaultCountry() != null && !req.getDefaultCountry().isBlank()) {
            entity.setDefaultCountry(req.getDefaultCountry().trim());
        }
        if (req.getSupportedLanguages() != null && !req.getSupportedLanguages().isEmpty()) {
            String joined = String.join(",", req.getSupportedLanguages().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList());
            if (!joined.isEmpty()) {
                entity.setSupportedLanguages(joined);
            }
        }
        if (req.getDefaultLanguage() != null && !req.getDefaultLanguage().isBlank()) {
            entity.setDefaultLanguage(req.getDefaultLanguage().trim());
        }
        entity.setRequirePhotoConsent(req.isRequirePhotoConsent());
        return toDto(configRepository.save(entity));
    }

    private RegistrationConfigDto toDto(PatientRegistrationConfig e) {
        List<String> langs = e.getSupportedLanguages() == null
                ? List.of("English", "Hindi")
                : Arrays.stream(e.getSupportedLanguages().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();
        return RegistrationConfigDto.builder()
                .allowEstimatedAge(e.isAllowEstimatedAge())
                .defaultAgeUnit(e.getDefaultAgeUnit())
                .addressMode(e.getAddressMode())
                .defaultCountry(e.getDefaultCountry())
                .supportedLanguages(langs)
                .defaultLanguage(e.getDefaultLanguage())
                .requirePhotoConsent(e.isRequirePhotoConsent())
                .build();
    }
}
