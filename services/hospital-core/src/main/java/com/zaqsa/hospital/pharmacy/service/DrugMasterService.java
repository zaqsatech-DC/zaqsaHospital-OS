package com.zaqsa.hospital.pharmacy.service;

import com.zaqsa.hospital.pharmacy.config.TenantContext;
import com.zaqsa.hospital.pharmacy.dto.DrugDto;
import com.zaqsa.hospital.pharmacy.entity.DrugMaster;
import com.zaqsa.hospital.pharmacy.entity.DrugSchedule;
import com.zaqsa.hospital.pharmacy.exception.ResourceNotFoundException;
import com.zaqsa.hospital.pharmacy.repository.DrugMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DrugMasterService {

    private final DrugMasterRepository drugMasterRepository;

    @Transactional
    public DrugDto create(DrugDto request) {
        Long tenantId = TenantContext.getTenantId();
        if (request.getDrugCode() != null && !request.getDrugCode().isBlank()
                && drugMasterRepository.existsByDrugCodeAndTenantId(request.getDrugCode(), tenantId)) {
            throw new IllegalArgumentException("Drug code already exists for tenant: " + request.getDrugCode());
        }

        DrugMaster entity = DrugMaster.builder()
                .tenantId(tenantId)
                .name(request.getName())
                .genericName(request.getGenericName())
                .brandName(request.getBrandName())
                .drugCode(request.getDrugCode())
                .category(request.getCategory())
                .form(request.getForm())
                .strength(request.getStrength())
                .unit(request.getUnit())
                .schedule(request.getSchedule() != null ? request.getSchedule() : DrugSchedule.PRESCRIPTION)
                .isNarcotic(Boolean.TRUE.equals(request.getIsNarcotic()))
                .reorderLevel(request.getReorderLevel() != null ? request.getReorderLevel() : 0)
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        DrugMaster saved = drugMasterRepository.save(entity);
        log.info("Created DrugMaster id={} code={} tenant={}", saved.getId(), saved.getDrugCode(), tenantId);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public DrugDto getById(Long id) {
        Long tenantId = TenantContext.getTenantId();
        DrugMaster drug = drugMasterRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Drug not found with id: " + id));
        return toDto(drug);
    }

    @Transactional(readOnly = true)
    public Page<DrugDto> list(String query, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        Page<DrugMaster> page = (query != null && !query.isBlank())
                ? drugMasterRepository.findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(tenantId, query.trim(), pageable)
                : drugMasterRepository.findAllByTenantIdAndIsActiveTrue(tenantId, pageable);
        return page.map(this::toDto);
    }

    @Transactional
    public DrugDto update(Long id, DrugDto request) {
        Long tenantId = TenantContext.getTenantId();
        DrugMaster existing = drugMasterRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Drug not found with id: " + id));

        existing.setName(request.getName());
        existing.setGenericName(request.getGenericName());
        existing.setBrandName(request.getBrandName());
        if (request.getDrugCode() != null) {
            existing.setDrugCode(request.getDrugCode());
        }
        existing.setCategory(request.getCategory());
        existing.setForm(request.getForm());
        existing.setStrength(request.getStrength());
        existing.setUnit(request.getUnit());
        if (request.getSchedule() != null) {
            existing.setSchedule(request.getSchedule());
        }
        if (request.getIsNarcotic() != null) {
            existing.setIsNarcotic(request.getIsNarcotic());
        }
        if (request.getReorderLevel() != null) {
            existing.setReorderLevel(request.getReorderLevel());
        }
        if (request.getIsActive() != null) {
            existing.setIsActive(request.getIsActive());
        }

        DrugMaster saved = drugMasterRepository.save(existing);
        log.info("Updated DrugMaster id={} tenant={}", saved.getId(), tenantId);
        return toDto(saved);
    }

    @Transactional
    public void deactivate(Long id) {
        Long tenantId = TenantContext.getTenantId();
        DrugMaster existing = drugMasterRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Drug not found with id: " + id));
        existing.setIsActive(false);
        drugMasterRepository.save(existing);
        log.info("Deactivated DrugMaster id={} tenant={}", id, tenantId);
    }

    public DrugDto toDto(DrugMaster entity) {
        return DrugDto.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .name(entity.getName())
                .genericName(entity.getGenericName())
                .brandName(entity.getBrandName())
                .drugCode(entity.getDrugCode())
                .category(entity.getCategory())
                .form(entity.getForm())
                .strength(entity.getStrength())
                .unit(entity.getUnit())
                .schedule(entity.getSchedule())
                .isNarcotic(entity.getIsNarcotic())
                .reorderLevel(entity.getReorderLevel())
                .isActive(entity.getIsActive())
                .build();
    }
}
