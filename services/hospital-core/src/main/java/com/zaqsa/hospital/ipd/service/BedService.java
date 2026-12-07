package com.zaqsa.hospital.ipd.service;

import com.zaqsa.hospital.ipd.config.TenantContext;
import com.zaqsa.hospital.ipd.dto.BedDto;
import com.zaqsa.hospital.ipd.dto.ReleaseBedRequest;
import com.zaqsa.hospital.ipd.dto.ReserveBedRequest;
import com.zaqsa.hospital.ipd.entity.Bed;
import com.zaqsa.hospital.ipd.entity.BedStatus;
import com.zaqsa.hospital.ipd.entity.BedType;
import com.zaqsa.hospital.ipd.event.IpdEventPublisher;
import com.zaqsa.hospital.ipd.exception.BedCleaningPendingException;
import com.zaqsa.hospital.ipd.exception.BedNotAvailableException;
import com.zaqsa.hospital.ipd.exception.ResourceNotFoundException;
import com.zaqsa.hospital.ipd.repository.BedRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BedService {

    private final BedRepository bedRepository;
    private final IpdEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<BedDto> getAvailableBeds(UUID wardId, BedType bedType) {
        String tenantId = TenantContext.getTenantId();
        return bedRepository.findAvailableBeds(tenantId, wardId, bedType)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Atomically reserves an AVAILABLE bed using PESSIMISTIC_WRITE lock.
     */
    @Transactional
    public BedDto reserveBed(UUID bedId, ReserveBedRequest request) {
        String tenantId = TenantContext.getTenantId();
        Bed bed = bedRepository.lockBed(bedId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found: " + bedId));

        if (!Boolean.TRUE.equals(bed.getIsActive())) {
            throw new BedNotAvailableException("Bed " + bed.getBedNumber() + " is inactive");
        }

        if (bed.getStatus() != BedStatus.AVAILABLE) {
            throw new BedNotAvailableException(
                    "Bed " + bed.getBedNumber() + " cannot be reserved; current status is " + bed.getStatus());
        }

        BedStatus previousStatus = bed.getStatus();
        int holdMinutes = (request.getHoldMinutes() != null && request.getHoldMinutes() > 0)
                ? request.getHoldMinutes() : 30;

        bed.setStatus(BedStatus.RESERVED);
        bed.setCurrentPatientId(request.getPatientId());
        bed.setReservedBy(request.getReservedBy());
        bed.setReservedUntil(Instant.now().plus(holdMinutes, ChronoUnit.MINUTES));

        Bed saved = bedRepository.save(bed);
        eventPublisher.publishBedStatusChanged(saved, previousStatus, BedStatus.RESERVED);
        log.info("Reserved bed {} ({}) for patient {}", saved.getId(), saved.getBedNumber(), request.getPatientId());
        return toDto(saved);
    }

    /**
     * Releases a bed back to AVAILABLE.
     * Critical rule: If bed is BEING_CLEANED, it can ONLY transition to AVAILABLE
     * after housekeeping confirms cleaningVerified = true.
     */
    @Transactional
    public BedDto releaseBed(UUID bedId, ReleaseBedRequest request) {
        String tenantId = TenantContext.getTenantId();
        Bed bed = bedRepository.lockBed(bedId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found: " + bedId));

        BedStatus previousStatus = bed.getStatus();

        if (previousStatus == BedStatus.OCCUPIED) {
            throw new BedNotAvailableException(
                    "Bed " + bed.getBedNumber() + " is currently OCCUPIED. Discharge or transfer the patient first.");
        }

        if (previousStatus == BedStatus.BEING_CLEANED) {
            if (!Boolean.TRUE.equals(request.getCleaningVerified())) {
                throw new BedCleaningPendingException(
                        "Bed " + bed.getBedNumber() + " is BEING_CLEANED and cannot be released until housekeeping verifies cleaning.");
            }
            bed.setLastCleanedAt(Instant.now());
            bed.setCleaningVerifiedBy(request.getVerifiedBy());
        } else if (previousStatus == BedStatus.MAINTENANCE && !Boolean.TRUE.equals(request.getCleaningVerified())) {
            throw new BedCleaningPendingException(
                    "Bed " + bed.getBedNumber() + " is under MAINTENANCE and requires verification to release.");
        }

        bed.setStatus(BedStatus.AVAILABLE);
        bed.setCurrentPatientId(null);
        bed.setCurrentAdmissionId(null);
        bed.setReservedBy(null);
        bed.setReservedUntil(null);

        Bed saved = bedRepository.save(bed);
        eventPublisher.publishBedStatusChanged(saved, previousStatus, BedStatus.AVAILABLE);
        log.info("Released bed {} ({}) from {} to AVAILABLE by {}",
                saved.getId(), saved.getBedNumber(), previousStatus, request.getVerifiedBy());
        return toDto(saved);
    }

    /**
     * Marks a bed as BEING_CLEANED and triggers a housekeeping task event.
     */
    @Transactional
    public BedDto markCleaning(UUID bedId, UUID admissionId, String priority) {
        String tenantId = TenantContext.getTenantId();
        Bed bed = bedRepository.lockBed(bedId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found: " + bedId));

        BedStatus previousStatus = bed.getStatus();
        bed.setStatus(BedStatus.BEING_CLEANED);
        bed.setCurrentPatientId(null);
        bed.setCurrentAdmissionId(null);
        bed.setReservedBy(null);
        bed.setReservedUntil(null);

        Bed saved = bedRepository.save(bed);
        eventPublisher.publishBedStatusChanged(saved, previousStatus, BedStatus.BEING_CLEANED);
        eventPublisher.publishHousekeepingTask(saved, admissionId, "TERMINAL_CLEANING", priority != null ? priority : "HIGH");
        log.info("Marked bed {} ({}) as BEING_CLEANED", saved.getId(), saved.getBedNumber());
        return toDto(saved);
    }

    public BedDto toDto(Bed bed) {
        return BedDto.builder()
                .id(bed.getId())
                .wardId(bed.getWard().getId())
                .wardName(bed.getWard().getName())
                .wardCode(bed.getWard().getWardCode())
                .bedNumber(bed.getBedNumber())
                .roomNumber(bed.getRoomNumber())
                .bedType(bed.getBedType())
                .status(bed.getStatus())
                .dailyRate(bed.getDailyRate())
                .hasOxygen(bed.getHasOxygen())
                .hasVentilator(bed.getHasVentilator())
                .hasMonitor(bed.getHasMonitor())
                .isIsolation(bed.getIsIsolation())
                .currentPatientId(bed.getCurrentPatientId())
                .currentAdmissionId(bed.getCurrentAdmissionId())
                .reservedUntil(bed.getReservedUntil())
                .reservedBy(bed.getReservedBy())
                .lastCleanedAt(bed.getLastCleanedAt())
                .cleaningVerifiedBy(bed.getCleaningVerifiedBy())
                .build();
    }
}
