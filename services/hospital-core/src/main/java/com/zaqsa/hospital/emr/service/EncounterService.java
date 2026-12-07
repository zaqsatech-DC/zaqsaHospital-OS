package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.CreateEncounterRequest;
import com.zaqsa.hospital.emr.dto.EncounterDto;
import com.zaqsa.hospital.emr.entity.Encounter;
import com.zaqsa.hospital.emr.entity.EncounterStatus;
import com.zaqsa.hospital.emr.entity.EncounterType;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.repository.EncounterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EncounterService {

    private final EncounterRepository encounterRepository;

    @Transactional
    public EncounterDto openEncounter(CreateEncounterRequest request) {
        String tenantId = TenantContext.getCurrentTenant();

        // Emergency encounters can open without patient demographics
        if (request.getEncounterType() != EncounterType.EMERGENCY && request.getPatientId() == null) {
            throw new IllegalArgumentException("patientId is required for non-emergency encounters");
        }

        String tempRef = request.getTemporaryPatientRef();
        if (request.getEncounterType() == EncounterType.EMERGENCY && request.getPatientId() == null
                && (tempRef == null || tempRef.isBlank())) {
            tempRef = "ER-ANON-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }

        Encounter encounter = Encounter.builder()
            .tenantId(tenantId)
            .branchId(request.getBranchId())
            .patientId(request.getPatientId())
            .temporaryPatientRef(tempRef)
            .appointmentId(request.getAppointmentId())
            .departmentId(request.getDepartmentId())
            .attendingDoctorId(request.getAttendingDoctorId())
            .encounterType(request.getEncounterType())
            .status(EncounterStatus.OPEN)
            .chiefComplaint(request.getChiefComplaint())
            .triageLevel(request.getTriageLevel())
            .openedAt(Instant.now())
            .build();

        Encounter saved = encounterRepository.save(encounter);
        log.info("Opened encounter id={}, type={}, tenant={}", saved.getId(), saved.getEncounterType(), tenantId);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public EncounterDto getById(UUID encounterId) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = findEncounterOrThrow(encounterId, tenantId);
        return toDto(encounter);
    }

    @Transactional(readOnly = true)
    public List<EncounterDto> getByPatient(UUID patientId) {
        String tenantId = TenantContext.getCurrentTenant();
        return encounterRepository.findByPatientIdAndTenantIdOrderByOpenedAtDesc(patientId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional
    public EncounterDto closeEncounter(UUID encounterId, UUID closedBy) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = findEncounterOrThrow(encounterId, tenantId);

        if (encounter.getStatus() == EncounterStatus.CLOSED || encounter.getStatus() == EncounterStatus.CANCELLED) {
            throw new IllegalStateException("Encounter is already " + encounter.getStatus());
        }

        encounter.setStatus(EncounterStatus.CLOSED);
        encounter.setClosedAt(Instant.now());
        encounter.setClosedBy(closedBy);

        Encounter saved = encounterRepository.save(encounter);
        log.info("Closed encounter id={}, closedBy={}, tenant={}", encounterId, closedBy, tenantId);
        return toDto(saved);
    }

    @Transactional
    public EncounterDto cancelEncounter(UUID encounterId, UUID cancelledBy, String reason) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = findEncounterOrThrow(encounterId, tenantId);

        if (encounter.getStatus() == EncounterStatus.CLOSED) {
            throw new IllegalStateException("Cannot cancel a closed encounter");
        }
        if (encounter.getStatus() == EncounterStatus.CANCELLED) {
            throw new IllegalStateException("Encounter is already cancelled");
        }

        encounter.setStatus(EncounterStatus.CANCELLED);
        encounter.setClosedAt(Instant.now());
        encounter.setClosedBy(cancelledBy);
        encounter.setCancellationReason(reason);

        Encounter saved = encounterRepository.save(encounter);
        log.info("Cancelled encounter id={}, reason={}, tenant={}", encounterId, reason, tenantId);
        return toDto(saved);
    }

    private Encounter findEncounterOrThrow(UUID encounterId, String tenantId) {
        return encounterRepository.findByIdAndTenantId(encounterId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Encounter not found: " + encounterId));
    }

    private EncounterDto toDto(Encounter e) {
        return EncounterDto.builder()
            .id(e.getId())
            .tenantId(e.getTenantId())
            .branchId(e.getBranchId())
            .patientId(e.getPatientId())
            .temporaryPatientRef(e.getTemporaryPatientRef())
            .appointmentId(e.getAppointmentId())
            .departmentId(e.getDepartmentId())
            .attendingDoctorId(e.getAttendingDoctorId())
            .encounterType(e.getEncounterType())
            .status(e.getStatus())
            .chiefComplaint(e.getChiefComplaint())
            .triageLevel(e.getTriageLevel())
            .openedAt(e.getOpenedAt())
            .closedAt(e.getClosedAt())
            .closedBy(e.getClosedBy())
            .cancellationReason(e.getCancellationReason())
            .createdAt(e.getCreatedAt())
            .updatedAt(e.getUpdatedAt())
            .build();
    }
}
