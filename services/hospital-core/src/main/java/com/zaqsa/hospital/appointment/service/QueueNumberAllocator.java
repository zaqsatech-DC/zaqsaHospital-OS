package com.zaqsa.hospital.appointment.service;

import com.zaqsa.hospital.appointment.dto.QueueDtos.IssueTokenRequest;
import com.zaqsa.hospital.appointment.entity.*;
import com.zaqsa.hospital.appointment.exception.QueueConflictException;
import com.zaqsa.hospital.appointment.repository.DoctorQueueSessionRepository;
import com.zaqsa.hospital.appointment.repository.QueueEventRepository;
import com.zaqsa.hospital.appointment.repository.QueueTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class QueueNumberAllocator {

    private static final List<QueueTokenStatus> ACTIVE_STATUSES = List.of(
            QueueTokenStatus.WAITING,
            QueueTokenStatus.IN_CONSULTATION,
            QueueTokenStatus.SKIPPED
    );

    private final DoctorQueueSessionRepository sessionRepository;
    private final QueueTokenRepository tokenRepository;
    private final QueueEventRepository eventRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public DoctorQueueSession insertSessionIfAbsent(
            String tenantId,
            Long doctorId,
            LocalDate queueDate,
            DoctorOpdTiming timing
    ) {
        Optional<DoctorQueueSession> existing = sessionRepository
                .findByTenantIdAndDoctorIdAndQueueDateAndTimingId(tenantId, doctorId, queueDate, timing.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        DoctorQueueSession created = DoctorQueueSession.builder()
                .tenantId(tenantId)
                .doctorId(doctorId)
                .queueDate(queueDate)
                .timingId(timing.getId())
                .label(timing.getLabel())
                .startTime(timing.getStartTime())
                .endTime(timing.getEndTime())
                .maxTokens(timing.getMaxTokens())
                .avgMinutes(timing.getAvgMinutes() != null ? timing.getAvgMinutes() : 10)
                .status(QueueSessionStatus.NOT_STARTED)
                .build();
        return sessionRepository.saveAndFlush(created);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public QueueToken allocateAndInsertToken(
            String tenantId,
            DoctorQueueSession session,
            LocalDate queueDate,
            IssueTokenRequest req,
            String normalizedUhid,
            String actorId
    ) {
        DoctorQueueSession lockedSession = sessionRepository.lockByIdAndTenantId(session.getId(), tenantId)
                .orElse(session);

        Optional<QueueToken> existingActive = tokenRepository
                .findFirstByTenantIdAndDoctorIdAndQueueDateAndSessionIdAndPatientUhidAndStatusIn(
                        tenantId, req.getDoctorId(), queueDate, lockedSession.getId(), normalizedUhid, ACTIVE_STATUSES
                );
        if (existingActive.isPresent()) {
            return existingActive.get();
        }

        if (lockedSession.getMaxTokens() != null) {
            long activeCount = tokenRepository.countByTenantIdAndSessionIdAndStatusIn(
                    tenantId, lockedSession.getId(), ACTIVE_STATUSES);
            if (activeCount >= lockedSession.getMaxTokens()) {
                throw new QueueConflictException("Today's tokens are full");
            }
        }

        Integer maxNum = tokenRepository.findMaxTokenNumberForSession(
                tenantId, req.getDoctorId(), queueDate, lockedSession.getId());
        int nextNumber = (maxNum != null ? maxNum : 0) + 1;

        QueueToken token = QueueToken.builder()
                .tenantId(tenantId)
                .branchId(req.getBranchId() != null && !req.getBranchId().isBlank() ? req.getBranchId().trim() : "1")
                .doctorId(req.getDoctorId())
                .doctorName(req.getDoctorName())
                .departmentId(req.getDepartmentId())
                .sessionId(session.getId())
                .patientId(req.getPatientId().trim())
                .patientUhid(normalizedUhid)
                .patientName(req.getPatientName())
                .queueDate(queueDate)
                .tokenNumber(nextNumber)
                .status(QueueTokenStatus.WAITING)
                .source(req.getSource() != null ? req.getSource() : QueueTokenSource.RECEPTION)
                .chiefComplaint(req.getChiefComplaint())
                .issuedBy(actorId)
                .updatedBy(actorId)
                .build();

        QueueToken saved = tokenRepository.saveAndFlush(token);

        eventRepository.save(QueueEvent.builder()
                .tenantId(tenantId)
                .tokenId(saved.getId())
                .sessionId(session.getId())
                .action("ISSUED")
                .fromStatus(null)
                .toStatus(QueueTokenStatus.WAITING.name())
                .byUserId(actorId)
                .build());

        return saved;
    }
}
