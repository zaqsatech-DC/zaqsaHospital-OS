package com.zaqsa.hospital.ipd.service;

import com.zaqsa.hospital.ipd.config.TenantContext;
import com.zaqsa.hospital.ipd.dto.SurgeryChecklistRequest;
import com.zaqsa.hospital.ipd.dto.SurgeryRequest;
import com.zaqsa.hospital.ipd.dto.SurgeryScheduleDto;
import com.zaqsa.hospital.ipd.dto.SurgeryStatusRequest;
import com.zaqsa.hospital.ipd.entity.Admission;
import com.zaqsa.hospital.ipd.entity.OperationTheatre;
import com.zaqsa.hospital.ipd.entity.SurgerySchedule;
import com.zaqsa.hospital.ipd.entity.SurgeryStatus;
import com.zaqsa.hospital.ipd.exception.InvalidStateTransitionException;
import com.zaqsa.hospital.ipd.exception.ResourceNotFoundException;
import com.zaqsa.hospital.ipd.exception.TheatreConflictException;
import com.zaqsa.hospital.ipd.repository.AdmissionRepository;
import com.zaqsa.hospital.ipd.repository.OperationTheatreRepository;
import com.zaqsa.hospital.ipd.repository.SurgeryScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SurgeryService {

    private final SurgeryScheduleRepository surgeryScheduleRepository;
    private final OperationTheatreRepository theatreRepository;
    private final AdmissionRepository admissionRepository;

    @Transactional
    public SurgeryScheduleDto scheduleSurgery(SurgeryRequest request) {
        String tenantId = TenantContext.getTenantId();
        String branchId = TenantContext.getBranchId();

        if (!request.getScheduledEnd().isAfter(request.getScheduledStart())) {
            throw new IllegalArgumentException("Scheduled end time must be after scheduled start time");
        }

        OperationTheatre theatre = theatreRepository.findByIdAndTenantId(request.getTheatreId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Operation theatre not found: " + request.getTheatreId()));

        if (!Boolean.TRUE.equals(theatre.getIsActive())) {
            throw new TheatreConflictException("Operation theatre " + theatre.getTheatreCode() + " is inactive");
        }

        // Prevent OT slot conflicts
        List<SurgerySchedule> conflicts = surgeryScheduleRepository.checkTheatreConflict(
                tenantId,
                theatre.getId(),
                request.getScheduledStart(),
                request.getScheduledEnd(),
                null
        );

        if (!conflicts.isEmpty()) {
            throw new TheatreConflictException(
                    "Operation theatre " + theatre.getTheatreCode()
                            + " already has a scheduled surgery overlapping "
                            + request.getScheduledStart() + " to " + request.getScheduledEnd());
        }

        Admission admission = null;
        if (request.getAdmissionId() != null) {
            admission = admissionRepository.findByIdAndTenantId(request.getAdmissionId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Admission not found: " + request.getAdmissionId()));
        }

        SurgerySchedule schedule = SurgerySchedule.builder()
                .tenantId(tenantId)
                .branchId(branchId)
                .theatre(theatre)
                .admission(admission)
                .patientId(request.getPatientId())
                .leadSurgeonId(request.getLeadSurgeonId())
                .anesthesiologistId(request.getAnesthesiologistId())
                .procedureName(request.getProcedureName())
                .procedureCode(request.getProcedureCode())
                .anesthesiaType(request.getAnesthesiaType())
                .status(SurgeryStatus.SCHEDULED)
                .scheduledStart(request.getScheduledStart())
                .scheduledEnd(request.getScheduledEnd())
                .preOpNotes(request.getPreOpNotes())
                .build();

        SurgerySchedule saved = surgeryScheduleRepository.save(schedule);
        log.info("Scheduled surgery {} in theatre {} from {} to {}",
                saved.getId(), theatre.getTheatreCode(), saved.getScheduledStart(), saved.getScheduledEnd());
        return toDto(saved);
    }

    @Transactional
    public SurgeryScheduleDto recordChecklist(UUID surgeryId, SurgeryChecklistRequest request) {
        String tenantId = TenantContext.getTenantId();
        SurgerySchedule schedule = surgeryScheduleRepository.findByIdAndTenantId(surgeryId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Surgery schedule not found: " + surgeryId));

        boolean signIn = Boolean.TRUE.equals(request.getSignInCompleted());
        boolean timeOut = Boolean.TRUE.equals(request.getTimeOutCompleted());
        boolean signOut = Boolean.TRUE.equals(request.getSignOutCompleted());

        schedule.setSignInCompleted(signIn);
        schedule.setTimeOutCompleted(timeOut);
        schedule.setSignOutCompleted(signOut);

        // Pre-incision safety gate requires Sign-In and Time-Out to be completed
        boolean completed = signIn && timeOut;
        schedule.setChecklistCompleted(completed);
        schedule.setChecklistVerifiedBy(request.getVerifiedBy());
        schedule.setChecklistVerifiedAt(Instant.now());

        SurgerySchedule saved = surgeryScheduleRepository.save(schedule);
        log.info("Updated surgical safety checklist for surgery {}: completed={}", surgeryId, completed);
        return toDto(saved);
    }

    /**
     * Updates OT surgery status.
     * Critical rule: Surgery safety checklist MUST be completed before moving to IN_PROGRESS.
     */
    @Transactional
    public SurgeryScheduleDto updateStatus(UUID surgeryId, SurgeryStatusRequest request) {
        String tenantId = TenantContext.getTenantId();
        SurgerySchedule schedule = surgeryScheduleRepository.findByIdAndTenantId(surgeryId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Surgery schedule not found: " + surgeryId));

        SurgeryStatus current = schedule.getStatus();
        SurgeryStatus target = request.getStatus();

        if (current == SurgeryStatus.CANCELLED || current == SurgeryStatus.COMPLETED) {
            throw new InvalidStateTransitionException(
                    "Cannot change status of surgery that is already " + current);
        }

        if (target == SurgeryStatus.IN_PROGRESS) {
            if (!Boolean.TRUE.equals(schedule.getChecklistCompleted())) {
                throw new InvalidStateTransitionException(
                        "Surgery safety checklist (Sign-In & Time-Out) must be completed before moving OT status to IN_PROGRESS");
            }
            if (schedule.getActualStart() == null) {
                schedule.setActualStart(Instant.now());
            }
        }

        if (target == SurgeryStatus.COMPLETED || target == SurgeryStatus.POST_OP) {
            if (schedule.getActualEnd() == null) {
                schedule.setActualEnd(Instant.now());
            }
        }

        if (request.getNotes() != null) {
            schedule.setPostOpNotes(request.getNotes());
        }

        schedule.setStatus(target);
        SurgerySchedule saved = surgeryScheduleRepository.save(schedule);
        log.info("Surgery {} status changed {} -> {}", surgeryId, current, target);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<OperationTheatre> listTheatres() {
        return theatreRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(TenantContext.getTenantId());
    }

    @Transactional
    public OperationTheatre createTheatre(OperationTheatre req) {
        String tenantId = TenantContext.getTenantId();
        String branchId = (req.getBranchId() != null && !req.getBranchId().isBlank())
                ? req.getBranchId()
                : TenantContext.getBranchId();
        OperationTheatre ot = OperationTheatre.builder()
                .tenantId(tenantId)
                .branchId(branchId)
                .theatreCode(req.getTheatreCode().trim().toUpperCase())
                .name(req.getName().trim())
                .floor(req.getFloor())
                .specialty(req.getSpecialty())
                .hasLaminarFlow(Boolean.TRUE.equals(req.getHasLaminarFlow()))
                .isActive(true)
                .build();
        return theatreRepository.save(ot);
    }

    private SurgeryScheduleDto toDto(SurgerySchedule s) {
        return SurgeryScheduleDto.builder()
                .id(s.getId())
                .theatreId(s.getTheatre().getId())
                .theatreCode(s.getTheatre().getTheatreCode())
                .theatreName(s.getTheatre().getName())
                .admissionId(s.getAdmission() != null ? s.getAdmission().getId() : null)
                .patientId(s.getPatientId())
                .leadSurgeonId(s.getLeadSurgeonId())
                .anesthesiologistId(s.getAnesthesiologistId())
                .procedureName(s.getProcedureName())
                .procedureCode(s.getProcedureCode())
                .anesthesiaType(s.getAnesthesiaType())
                .status(s.getStatus())
                .scheduledStart(s.getScheduledStart())
                .scheduledEnd(s.getScheduledEnd())
                .actualStart(s.getActualStart())
                .actualEnd(s.getActualEnd())
                .signInCompleted(s.getSignInCompleted())
                .timeOutCompleted(s.getTimeOutCompleted())
                .signOutCompleted(s.getSignOutCompleted())
                .checklistCompleted(s.getChecklistCompleted())
                .checklistVerifiedBy(s.getChecklistVerifiedBy())
                .checklistVerifiedAt(s.getChecklistVerifiedAt())
                .preOpNotes(s.getPreOpNotes())
                .postOpNotes(s.getPostOpNotes())
                .build();
    }
}
