package com.zaqsa.hospital.ipd.service;

import com.zaqsa.hospital.ipd.config.TenantContext;
import com.zaqsa.hospital.ipd.dto.AdmissionDto;
import com.zaqsa.hospital.ipd.dto.AdmissionRequest;
import com.zaqsa.hospital.ipd.dto.DischargeRequest;
import com.zaqsa.hospital.ipd.dto.TransferBedRequest;
import com.zaqsa.hospital.ipd.entity.*;
import com.zaqsa.hospital.ipd.event.IpdEventPublisher;
import com.zaqsa.hospital.ipd.exception.BedNotAvailableException;
import com.zaqsa.hospital.ipd.exception.InvalidStateTransitionException;
import com.zaqsa.hospital.ipd.exception.ResourceNotFoundException;
import com.zaqsa.hospital.ipd.repository.AdmissionRepository;
import com.zaqsa.hospital.ipd.repository.BedRepository;
import com.zaqsa.hospital.ipd.repository.BedTransferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Year;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdmissionService {

    private final AdmissionRepository admissionRepository;
    private final BedRepository bedRepository;
    private final BedTransferRepository bedTransferRepository;
    private final IpdEventPublisher eventPublisher;

    @Transactional
    public AdmissionDto admitPatient(AdmissionRequest request) {
        String tenantId = TenantContext.getTenantId();
        String branchId = TenantContext.getBranchId();

        admissionRepository.findActiveAdmissionByPatient(tenantId, request.getPatientId())
                .ifPresent(existing -> {
                    throw new InvalidStateTransitionException(
                            "Patient " + request.getPatientId() + " already has an active admission: "
                                    + existing.getAdmissionNumber());
                });

        Bed bed = bedRepository.lockBed(request.getBedId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found: " + request.getBedId()));

        validateBedForAdmission(bed, request.getPatientId());

        BedStatus previousBedStatus = bed.getStatus();
        String admissionNumber = generateAdmissionNumber();

        Admission admission = Admission.builder()
                .tenantId(tenantId)
                .branchId(branchId)
                .admissionNumber(admissionNumber)
                .patientId(request.getPatientId())
                .patientUhid(request.getPatientUhid())
                .encounterId(request.getEncounterId())
                .attendingDoctorId(request.getAttendingDoctorId())
                .currentBed(bed)
                .currentWard(bed.getWard())
                .admissionType(request.getAdmissionType())
                .status(AdmissionStatus.ADMITTED)
                .chiefComplaint(request.getChiefComplaint())
                .provisionalDiagnosis(request.getProvisionalDiagnosis())
                .admittedAt(Instant.now())
                .expectedDischargeAt(request.getExpectedDischargeAt())
                .admittedBy(request.getAdmittedBy())
                .notes(request.getNotes())
                .build();

        Admission savedAdmission = admissionRepository.save(admission);

        bed.setStatus(BedStatus.OCCUPIED);
        bed.setCurrentPatientId(request.getPatientId());
        bed.setCurrentAdmissionId(savedAdmission.getId());
        bed.setReservedBy(null);
        bed.setReservedUntil(null);
        Bed savedBed = bedRepository.save(bed);

        eventPublisher.publishBedStatusChanged(savedBed, previousBedStatus, BedStatus.OCCUPIED);
        log.info("Admitted patient {} to bed {} ({}), admission={}",
                request.getPatientId(), savedBed.getBedNumber(), savedBed.getWard().getWardCode(), admissionNumber);

        return toDto(savedAdmission);
    }

    /**
     * Transfers an admitted patient from their current bed to a target bed.
     * State machine: ADMITTED/TRANSFERRED -> TRANSFERRED.
     * Old bed -> BEING_CLEANED (with housekeeping task), new bed -> OCCUPIED.
     */
    @Transactional
    public AdmissionDto transferBed(UUID admissionId, TransferBedRequest request) {
        String tenantId = TenantContext.getTenantId();
        String branchId = TenantContext.getBranchId();

        Admission admission = admissionRepository.findByIdAndTenantId(admissionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found: " + admissionId));

        if (admission.getStatus() != AdmissionStatus.ADMITTED && admission.getStatus() != AdmissionStatus.TRANSFERRED) {
            throw new InvalidStateTransitionException(
                    "Cannot transfer admission in status " + admission.getStatus());
        }

        UUID sourceBedId = admission.getCurrentBed().getId();
        UUID targetBedId = request.getTargetBedId();
        if (sourceBedId.equals(targetBedId)) {
            throw new IllegalArgumentException("Target bed must be different from current bed");
        }

        // Lock in deterministic UUID order to prevent deadlocks
        Bed sourceBed;
        Bed targetBed;
        if (sourceBedId.compareTo(targetBedId) < 0) {
            sourceBed = bedRepository.lockBed(sourceBedId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Source bed not found: " + sourceBedId));
            targetBed = bedRepository.lockBed(targetBedId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target bed not found: " + targetBedId));
        } else {
            targetBed = bedRepository.lockBed(targetBedId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target bed not found: " + targetBedId));
            sourceBed = bedRepository.lockBed(sourceBedId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Source bed not found: " + sourceBedId));
        }

        validateBedForAdmission(targetBed, admission.getPatientId());

        BedStatus prevSourceStatus = sourceBed.getStatus();
        BedStatus prevTargetStatus = targetBed.getStatus();

        // Record transfer audit
        BedTransfer transfer = BedTransfer.builder()
                .tenantId(tenantId)
                .branchId(branchId)
                .admission(admission)
                .fromBed(sourceBed)
                .toBed(targetBed)
                .fromWard(sourceBed.getWard())
                .toWard(targetBed.getWard())
                .reason(request.getReason())
                .transferredBy(request.getTransferredBy())
                .transferredAt(Instant.now())
                .build();
        bedTransferRepository.save(transfer);

        // Release old bed to BEING_CLEANED and trigger housekeeping
        sourceBed.setStatus(BedStatus.BEING_CLEANED);
        sourceBed.setCurrentPatientId(null);
        sourceBed.setCurrentAdmissionId(null);
        bedRepository.save(sourceBed);

        // Occupy target bed
        targetBed.setStatus(BedStatus.OCCUPIED);
        targetBed.setCurrentPatientId(admission.getPatientId());
        targetBed.setCurrentAdmissionId(admission.getId());
        targetBed.setReservedBy(null);
        targetBed.setReservedUntil(null);
        bedRepository.save(targetBed);

        // Update admission state
        admission.setCurrentBed(targetBed);
        admission.setCurrentWard(targetBed.getWard());
        admission.setStatus(AdmissionStatus.TRANSFERRED);
        Admission savedAdmission = admissionRepository.save(admission);

        eventPublisher.publishBedStatusChanged(sourceBed, prevSourceStatus, BedStatus.BEING_CLEANED);
        eventPublisher.publishHousekeepingTask(sourceBed, admission.getId(), "TERMINAL_CLEANING", "HIGH");
        eventPublisher.publishBedStatusChanged(targetBed, prevTargetStatus, BedStatus.OCCUPIED);

        log.info("Transferred admission {} from bed {} to bed {}",
                admission.getAdmissionNumber(), sourceBed.getBedNumber(), targetBed.getBedNumber());
        return toDto(savedAdmission);
    }

    /**
     * Discharges (or marks EXPIRED) an active admission.
     * State machine: ADMITTED/TRANSFERRED -> DISCHARGED | EXPIRED.
     * Marks bed as BEING_CLEANED and triggers housekeeping task creation.
     */
    @Transactional
    public AdmissionDto dischargePatient(UUID admissionId, DischargeRequest request) {
        String tenantId = TenantContext.getTenantId();
        Admission admission = admissionRepository.findByIdAndTenantId(admissionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found: " + admissionId));

        if (admission.getStatus() != AdmissionStatus.ADMITTED && admission.getStatus() != AdmissionStatus.TRANSFERRED) {
            throw new InvalidStateTransitionException(
                    "Cannot discharge admission in status " + admission.getStatus());
        }

        boolean isExpired = Boolean.TRUE.equals(request.getExpired())
                || "EXPIRED".equalsIgnoreCase(request.getDisposition());
        AdmissionStatus targetStatus = isExpired ? AdmissionStatus.EXPIRED : AdmissionStatus.DISCHARGED;

        admission.setStatus(targetStatus);
        admission.setDischargedAt(Instant.now());
        admission.setDischargeSummary(request.getDischargeSummary());
        admission.setDischargeDisposition(isExpired ? "EXPIRED" : request.getDisposition());
        admission.setDischargedBy(request.getDischargedBy());
        Admission savedAdmission = admissionRepository.save(admission);

        Bed bed = bedRepository.lockBed(admission.getCurrentBed().getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found: " + admission.getCurrentBed().getId()));

        BedStatus prevStatus = bed.getStatus();
        bed.setStatus(BedStatus.BEING_CLEANED);
        bed.setCurrentPatientId(null);
        bed.setCurrentAdmissionId(null);
        Bed savedBed = bedRepository.save(bed);

        eventPublisher.publishBedStatusChanged(savedBed, prevStatus, BedStatus.BEING_CLEANED);
        eventPublisher.publishHousekeepingTask(savedBed, savedAdmission.getId(), "TERMINAL_CLEANING", "HIGH");

        log.info("Admission {} transitioned to {}, bed {} marked BEING_CLEANED",
                savedAdmission.getAdmissionNumber(), targetStatus, savedBed.getBedNumber());

        return toDto(savedAdmission);
    }

    @Transactional(readOnly = true)
    public AdmissionDto getAdmission(UUID admissionId) {
        String tenantId = TenantContext.getTenantId();
        Admission admission = admissionRepository.findByIdAndTenantId(admissionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found: " + admissionId));
        return toDto(admission);
    }

    private void validateBedForAdmission(Bed bed, UUID patientId) {
        if (!Boolean.TRUE.equals(bed.getIsActive())) {
            throw new BedNotAvailableException("Bed " + bed.getBedNumber() + " is inactive");
        }
        if (bed.getStatus() == BedStatus.AVAILABLE) {
            return;
        }
        if (bed.getStatus() == BedStatus.RESERVED
                && patientId.equals(bed.getCurrentPatientId())
                && (bed.getReservedUntil() == null || bed.getReservedUntil().isAfter(Instant.now()))) {
            return;
        }
        throw new BedNotAvailableException(
                "Bed " + bed.getBedNumber() + " is not available (current status: " + bed.getStatus() + ")");
    }

    private String generateAdmissionNumber() {
        String shortUuid = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return "ADM-" + Year.now().getValue() + "-" + shortUuid;
    }

    private AdmissionDto toDto(Admission admission) {
        return AdmissionDto.builder()
                .id(admission.getId())
                .admissionNumber(admission.getAdmissionNumber())
                .patientId(admission.getPatientId())
                .patientUhid(admission.getPatientUhid())
                .encounterId(admission.getEncounterId())
                .attendingDoctorId(admission.getAttendingDoctorId())
                .bedId(admission.getCurrentBed().getId())
                .bedNumber(admission.getCurrentBed().getBedNumber())
                .wardId(admission.getCurrentWard().getId())
                .wardName(admission.getCurrentWard().getName())
                .admissionType(admission.getAdmissionType())
                .status(admission.getStatus())
                .chiefComplaint(admission.getChiefComplaint())
                .provisionalDiagnosis(admission.getProvisionalDiagnosis())
                .admittedAt(admission.getAdmittedAt())
                .expectedDischargeAt(admission.getExpectedDischargeAt())
                .dischargedAt(admission.getDischargedAt())
                .dischargeSummary(admission.getDischargeSummary())
                .dischargeDisposition(admission.getDischargeDisposition())
                .build();
    }
}
