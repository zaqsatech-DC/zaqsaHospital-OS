package com.zaqsa.hospital.hr.service;

import com.zaqsa.hospital.hr.config.TenantContext;
import com.zaqsa.hospital.hr.dto.CredentialVerificationDto;
import com.zaqsa.hospital.hr.dto.OnboardStaffRequest;
import com.zaqsa.hospital.hr.dto.StaffProfileDto;
import com.zaqsa.hospital.hr.entity.StaffProfile;
import com.zaqsa.hospital.hr.exception.DuplicateResourceException;
import com.zaqsa.hospital.hr.exception.InvalidHrStateException;
import com.zaqsa.hospital.hr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.hr.mapper.HrMapper;
import com.zaqsa.hospital.hr.repository.StaffProfileRepository;
import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class StaffService {

    private final StaffProfileRepository staffProfileRepository;
    private final HrMapper hrMapper;
    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Value("${hr.rabbitmq.exchange:zaqsa.hr.exchange}")
    private String hrExchange;

    @Value("${hr.rabbitmq.staff-deactivated-routing-key:hr.staff.deactivated}")
    private String staffDeactivatedRoutingKey;

    @Transactional
    public StaffProfileDto onboard(OnboardStaffRequest request) {
        Long tenantId = TenantContext.getTenantId();

        if (staffProfileRepository.existsByTenantIdAndEmployeeCode(tenantId, request.getEmployeeCode())) {
            throw new DuplicateResourceException("Employee code already exists for tenant: " + request.getEmployeeCode());
        }
        if (staffProfileRepository.existsByUserId(request.getUserId())) {
            throw new DuplicateResourceException("Staff profile already exists for userId: " + request.getUserId());
        }

        StaffProfile profile = StaffProfile.builder()
                .tenantId(tenantId)
                .userId(request.getUserId())
                .employeeCode(request.getEmployeeCode())
                .designation(request.getDesignation())
                .departmentId(request.getDepartmentId())
                .employmentType(request.getEmploymentType())
                .joinDate(request.getJoinDate())
                .registrationNumber(request.getRegistrationNumber())
                .specialization(request.getSpecialization())
                .qualification(request.getQualification())
                .documents(request.getDocuments())
                .isActive(true)
                .build();

        StaffProfile saved = staffProfileRepository.save(profile);
        log.info("Onboarded staff id={} code={} tenantId={}", saved.getId(), saved.getEmployeeCode(), tenantId);
        return hrMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public StaffProfileDto getStaffById(Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        StaffProfile profile = staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));
        return hrMapper.toDto(profile);
    }

    @Transactional(readOnly = true)
    public List<StaffProfileDto> listStaff(boolean activeOnly) {
        Long tenantId = TenantContext.getTenantId();
        List<StaffProfile> list = activeOnly
                ? staffProfileRepository.findAllByTenantIdAndIsActiveTrue(tenantId)
                : staffProfileRepository.findAllByTenantId(tenantId);
        return hrMapper.toStaffDtoList(list);
    }

    @Transactional(readOnly = true)
    public CredentialVerificationDto verifyCredentials(Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        StaffProfile profile = staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));

        boolean hasRegNumber = StringUtils.hasText(profile.getRegistrationNumber())
                && profile.getRegistrationNumber().trim().matches("^[A-Za-z0-9\\-/]{4,100}$");
        boolean hasQualification = StringUtils.hasText(profile.getQualification());
        boolean active = Boolean.TRUE.equals(profile.getIsActive());

        boolean verified = active && hasRegNumber && hasQualification;
        String message = verified
                ? "Credentials verified"
                : !active ? "Staff profile is inactive"
                : !hasRegNumber ? "Missing or invalid medical/council registration number"
                : "Missing qualification details";

        return CredentialVerificationDto.builder()
                .staffId(profile.getId())
                .employeeCode(profile.getEmployeeCode())
                .registrationNumber(profile.getRegistrationNumber())
                .qualification(profile.getQualification())
                .specialization(profile.getSpecialization())
                .verified(verified)
                .verificationMessage(message)
                .build();
    }

    @Transactional
    public StaffProfileDto deactivateStaff(Long staffId, LocalDate exitDate) {
        Long tenantId = TenantContext.getTenantId();
        StaffProfile profile = staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));

        if (Boolean.FALSE.equals(profile.getIsActive())) {
            throw new InvalidHrStateException("Staff profile is already deactivated: " + staffId);
        }

        LocalDate effectiveExitDate = exitDate != null ? exitDate : LocalDate.now();
        profile.setIsActive(false);
        profile.setExitDate(effectiveExitDate);
        StaffProfile saved = staffProfileRepository.save(profile);

        Map<String, Object> event = Map.of(
                "eventType", "STAFF_DEACTIVATED",
                "tenantId", tenantId,
                "staffId", saved.getId(),
                "userId", saved.getUserId(),
                "employeeCode", saved.getEmployeeCode(),
                "exitDate", effectiveExitDate.toString()
        );
        rabbitPublisher.publish(hrExchange, staffDeactivatedRoutingKey, event);

        log.info("Deactivated and revoked access for staffId={} userId={} tenantId={}",
                saved.getId(), saved.getUserId(), tenantId);
        return hrMapper.toDto(saved);
    }
}
