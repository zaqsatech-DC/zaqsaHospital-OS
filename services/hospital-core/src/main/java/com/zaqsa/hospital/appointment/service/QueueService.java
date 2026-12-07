package com.zaqsa.hospital.appointment.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.appointment.dto.QueueDtos.*;
import com.zaqsa.hospital.appointment.entity.*;
import com.zaqsa.hospital.appointment.exception.AppointmentNotFoundException;
import com.zaqsa.hospital.appointment.exception.QueueAccessDeniedException;
import com.zaqsa.hospital.appointment.exception.QueueConflictException;
import com.zaqsa.hospital.appointment.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class QueueService {

    private static final List<QueueTokenStatus> ACTIVE_TOKEN_STATUSES = List.of(
            QueueTokenStatus.WAITING,
            QueueTokenStatus.IN_CONSULTATION,
            QueueTokenStatus.SKIPPED
    );

    private final DoctorOpdTimingRepository timingRepository;
    private final DoctorQueueSessionRepository sessionRepository;
    private final QueueTokenRepository tokenRepository;
    private final QueueEventRepository eventRepository;
    private final QueueNumberAllocator allocator;

    private Clock clock = Clock.systemUTC();

    public void setClock(Clock clock) {
        this.clock = clock;
    }

    public ZoneId resolveZone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.of("Asia/Kolkata");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    public ZonedDateTime nowInTenantZone(String timezone) {
        return ZonedDateTime.now(clock).withZoneSameInstant(resolveZone(timezone));
    }

    // ── Doctor Weekly OPD Timings ─────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TimingEntryDto> getTimings(Long doctorId) {
        String tenantId = TenantContext.getCurrentTenant();
        return timingRepository.findByTenantIdAndDoctorIdOrderByWeekdayAscStartTimeAsc(tenantId, doctorId)
                .stream()
                .map(this::toTimingDto)
                .toList();
    }

    @Transactional
    public SaveTimingsResponse saveTimings(
            Long doctorId,
            SaveTimingsRequest req,
            String actorId,
            String timezone
    ) {
        String tenantId = TenantContext.getCurrentTenant();
        List<TimingEntryDto> incoming = req.getEntries() != null ? req.getEntries() : List.of();

        // 1. Validate time order and intra-day non-overlap among active rows
        Map<Integer, List<TimingEntryDto>> activeByDay = new HashMap<>();
        for (TimingEntryDto e : incoming) {
            if (!e.getEndTime().isAfter(e.getStartTime())) {
                throw new IllegalArgumentException(
                        "End time must be after start time for weekday " + e.getWeekday());
            }
            if (!Boolean.FALSE.equals(e.getActive())) {
                activeByDay.computeIfAbsent(e.getWeekday(), k -> new ArrayList<>()).add(e);
            }
        }

        for (Map.Entry<Integer, List<TimingEntryDto>> entry : activeByDay.entrySet()) {
            List<TimingEntryDto> list = entry.getValue();
            list.sort(Comparator.comparing(TimingEntryDto::getStartTime));
            for (int i = 1; i < list.size(); i++) {
                TimingEntryDto prev = list.get(i - 1);
                TimingEntryDto curr = list.get(i);
                if (curr.getStartTime().isBefore(prev.getEndTime())) {
                    throw new QueueConflictException(
                            "Overlapping OPD sessions on weekday " + entry.getKey()
                                    + " (" + prev.getStartTime() + "-" + prev.getEndTime()
                                    + " overlaps " + curr.getStartTime() + "-" + curr.getEndTime() + ")");
                }
            }
        }

        LocalDate today = nowInTenantZone(timezone).toLocalDate();
        List<DoctorOpdTiming> existingAll =
                timingRepository.findByTenantIdAndDoctorIdOrderByWeekdayAscStartTimeAsc(tenantId, doctorId);
        Map<Long, DoctorOpdTiming> existingById = new HashMap<>();
        for (DoctorOpdTiming t : existingAll) {
            existingById.put(t.getId(), t);
        }

        Set<Long> incomingActiveIds = new HashSet<>();
        for (TimingEntryDto dto : incoming) {
            if (dto.getId() != null && !Boolean.FALSE.equals(dto.getActive())) {
                incomingActiveIds.add(dto.getId());
            }
        }

        // 2. Protect today's sessions that already have issued tokens
        List<String> warnings = new ArrayList<>();
        for (DoctorOpdTiming oldTiming : existingAll) {
            Optional<DoctorQueueSession> todaySess = sessionRepository
                    .findByTenantIdAndDoctorIdAndQueueDateAndTimingId(tenantId, doctorId, today, oldTiming.getId());
            if (todaySess.isPresent() && tokenRepository.existsByTenantIdAndSessionId(tenantId, todaySess.get().getId())) {
                if (!incomingActiveIds.contains(oldTiming.getId())) {
                    throw new QueueConflictException(
                            "Cannot remove or deactivate a timing whose session today already has tokens");
                }
            }
        }

        List<DoctorOpdTiming> toKeepOrSave = new ArrayList<>();
        List<DoctorOpdTiming> toDelete = new ArrayList<>();

        Set<Long> matchedIds = new HashSet<>();
        for (TimingEntryDto dto : incoming) {
            DoctorOpdTiming entity;
            if (dto.getId() != null && existingById.containsKey(dto.getId())) {
                entity = existingById.get(dto.getId());
                matchedIds.add(dto.getId());

                boolean timesChanged = !Objects.equals(entity.getStartTime(), dto.getStartTime())
                        || !Objects.equals(entity.getEndTime(), dto.getEndTime());
                if (timesChanged) {
                    Optional<DoctorQueueSession> todaySess = sessionRepository
                            .findByTenantIdAndDoctorIdAndQueueDateAndTimingId(tenantId, doctorId, today, entity.getId());
                    if (todaySess.isPresent() && tokenRepository.existsByTenantIdAndSessionId(tenantId, todaySess.get().getId())) {
                        warnings.add("Session for today already has tokens; updated timings will apply to future days only.");
                    }
                }
            } else {
                entity = DoctorOpdTiming.builder()
                        .tenantId(tenantId)
                        .doctorId(doctorId)
                        .build();
            }

            entity.setDepartmentId(dto.getDepartmentId());
            entity.setBranchId(dto.getBranchId());
            entity.setWeekday(dto.getWeekday());
            entity.setStartTime(dto.getStartTime());
            entity.setEndTime(dto.getEndTime());
            entity.setLabel(dto.getLabel() != null && !dto.getLabel().isBlank() ? dto.getLabel().trim() : null);
            entity.setMaxTokens(dto.getMaxTokens());
            entity.setAvgMinutes(dto.getAvgMinutes() != null ? dto.getAvgMinutes() : 10);
            entity.setActive(dto.getActive() == null || dto.getActive());
            entity.setUpdatedBy(actorId);
            toKeepOrSave.add(entity);
        }

        for (DoctorOpdTiming oldTiming : existingAll) {
            if (!matchedIds.contains(oldTiming.getId())) {
                toDelete.add(oldTiming);
            }
        }

        if (!toDelete.isEmpty()) {
            timingRepository.deleteAll(toDelete);
        }
        List<DoctorOpdTiming> saved = timingRepository.saveAll(toKeepOrSave);

        List<TimingEntryDto> result = saved.stream()
                .sorted(Comparator.comparing(DoctorOpdTiming::getWeekday).thenComparing(DoctorOpdTiming::getStartTime))
                .map(this::toTimingDto)
                .toList();

        return SaveTimingsResponse.builder()
                .doctorId(doctorId)
                .timings(result)
                .warnings(warnings)
                .build();
    }

    // ── Lazy Session Creation ─────────────────────────────────────────────────

    public List<DoctorQueueSession> ensureSessionsForDate(String tenantId, Long doctorId, LocalDate date) {
        int isoWeekday = date.getDayOfWeek().getValue();
        List<DoctorOpdTiming> activeTimings = timingRepository
                .findByTenantIdAndDoctorIdAndWeekdayAndActiveTrueOrderByStartTimeAsc(tenantId, doctorId, isoWeekday);

        for (DoctorOpdTiming timing : activeTimings) {
            Optional<DoctorQueueSession> existing = sessionRepository
                    .findByTenantIdAndDoctorIdAndQueueDateAndTimingId(tenantId, doctorId, date, timing.getId());
            if (existing.isEmpty()) {
                try {
                    allocator.insertSessionIfAbsent(tenantId, doctorId, date, timing);
                } catch (DataIntegrityViolationException ignored) {
                    // Concurrent thread already created today's session for this timing
                }
            }
        }
        return sessionRepository.findByTenantIdAndDoctorIdAndQueueDateOrderByStartTimeAsc(tenantId, doctorId, date);
    }

    // ── Doctor Today Queue View ───────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DoctorTodayQueueDto getDoctorQueueForDate(Long doctorId, LocalDate requestedDate, String timezone) {
        String tenantId = TenantContext.getCurrentTenant();
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDate today = nowZoned.toLocalDate();
        LocalDate targetDate = requestedDate != null ? requestedDate : today;
        LocalTime nowTime = nowZoned.toLocalTime();

        List<DoctorQueueSession> sessions = ensureSessionsForDate(tenantId, doctorId, targetDate);
        List<QueueToken> dayTokens = tokenRepository
                .findByTenantIdAndDoctorIdAndQueueDateOrderBySessionIdAscTokenNumberAsc(tenantId, doctorId, targetDate);

        int doctorAvgMin = computeDoctorAvgMinutes(dayTokens);

        Map<Long, List<QueueToken>> tokensBySession = new HashMap<>();
        for (QueueToken t : dayTokens) {
            tokensBySession.computeIfAbsent(t.getSessionId(), k -> new ArrayList<>()).add(t);
        }

        List<SessionQueueViewDto> views = new ArrayList<>();
        for (DoctorQueueSession session : sessions) {
            List<QueueToken> sTokens = tokensBySession.getOrDefault(session.getId(), List.of());
            views.add(buildSessionView(session, sTokens, doctorAvgMin, targetDate, today, nowTime));
        }

        return DoctorTodayQueueDto.builder()
                .doctorId(doctorId)
                .date(targetDate)
                .timezone(resolveZone(timezone).getId())
                .sessions(views)
                .build();
    }

    // ── Issue Token (Concurrency-Safe Retry) ──────────────────────────────────

    public QueueTokenDto issueToken(
            IssueTokenRequest req,
            int openingMinutesBefore,
            String timezone,
            String actorId
    ) {
        return issueToken(req, openingMinutesBefore, timezone, actorId, false);
    }

    public QueueTokenDto issueToken(
            IssueTokenRequest req,
            int openingMinutesBefore,
            String timezone,
            String actorId,
            boolean demoIgnoreHours
    ) {
        String tenantId = TenantContext.getCurrentTenant();
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();

        List<DoctorQueueSession> sessions = ensureSessionsForDate(tenantId, req.getDoctorId(), today);
        if (sessions.isEmpty()) {
            throw new QueueConflictException("No OPD today for this doctor");
        }

        DoctorQueueSession session;
        if (req.getSessionId() != null) {
            session = sessions.stream()
                    .filter(s -> s.getId().equals(req.getSessionId()))
                    .findFirst()
                    .orElseThrow(() -> new AppointmentNotFoundException("Session not found for doctor today: " + req.getSessionId()));
        } else {
            session = pickBestOpenSession(sessions, nowTime, openingMinutesBefore, demoIgnoreHours);
        }

        if (session.getStatus() == QueueSessionStatus.CLOSED) {
            throw new QueueConflictException("Queue closed for this session");
        }
        if (!demoIgnoreHours) {
            LocalTime opensAt = subtractMinutesClamped(session.getStartTime(), openingMinutesBefore);
            if (nowTime.isBefore(opensAt)) {
                throw new IllegalStateException("Token issuing opens at " + opensAt);
            }
            if (nowTime.isAfter(session.getEndTime())) {
                throw new QueueConflictException("Session time has ended; no new tokens can be issued");
            }
        }

        String normalizedUhid = req.getPatientUhid().trim().toUpperCase();

        DataIntegrityViolationException lastConflict = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                QueueToken token = allocator.allocateAndInsertToken(
                        tenantId, session, today, req, normalizedUhid, actorId);
                return toTokenDto(token, session, nowZoned.toLocalDateTime());
            } catch (DataIntegrityViolationException ex) {
                lastConflict = ex;
                log.debug("Token numbering conflict retry {} for doctor={} session={}", attempt + 1, req.getDoctorId(), session.getId());
            }
        }
        throw new QueueConflictException("Could not allocate token under concurrent load, please try again: "
                + (lastConflict != null ? lastConflict.getMostSpecificCause().getMessage() : ""));
    }

    // ── Session Status Transitions ────────────────────────────────────────────

    @Transactional
    public SessionQueueViewDto updateSessionStatus(
            Long doctorId,
            Long sessionId,
            QueueSessionStatus nextStatus,
            String timezone,
            String actorId
    ) {
        String tenantId = TenantContext.getCurrentTenant();
        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(sessionId, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Queue session not found: " + sessionId));
        if (!session.getDoctorId().equals(doctorId)) {
            throw new IllegalArgumentException("Session does not belong to doctor " + doctorId);
        }

        QueueSessionStatus prev = session.getStatus();
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDateTime now = nowZoned.toLocalDateTime();

        if (nextStatus == QueueSessionStatus.RUNNING && session.getStartedAt() == null) {
            session.setStartedAt(now);
        }
        if (nextStatus == QueueSessionStatus.CLOSED) {
            session.setClosedAt(now);
        }
        session.setStatus(nextStatus);
        DoctorQueueSession saved = sessionRepository.save(session);

        recordEvent(tenantId, null, saved.getId(), "SESSION_" + nextStatus.name(), prev.name(), nextStatus.name(), actorId);

        List<QueueToken> dayTokens = tokenRepository
                .findByTenantIdAndDoctorIdAndQueueDateOrderBySessionIdAscTokenNumberAsc(tenantId, doctorId, saved.getQueueDate());
        int avgMin = computeDoctorAvgMinutes(dayTokens);
        List<QueueToken> sTokens = dayTokens.stream().filter(t -> t.getSessionId().equals(saved.getId())).toList();
        return buildSessionView(saved, sTokens, avgMin, saved.getQueueDate(), nowZoned.toLocalDate(), nowZoned.toLocalTime());
    }

    // ── Token State Transitions ───────────────────────────────────────────────

    @Transactional
    public SessionQueueViewDto callToken(Long tokenId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken token = loadTenantToken(tokenId, tenantId);
        if (token.getStatus() != QueueTokenStatus.WAITING) {
            throw new IllegalStateException("Only WAITING tokens can be called (current status: " + token.getStatus() + ")");
        }

        List<QueueToken> sessionTokens = tokenRepository
                .findByTenantIdAndSessionIdOrderByTokenNumberAsc(tenantId, token.getSessionId());
        boolean someoneInChamber = sessionTokens.stream().anyMatch(t -> t.getStatus() == QueueTokenStatus.IN_CONSULTATION);
        if (someoneInChamber) {
            throw new QueueConflictException("A patient is already in consultation; complete or skip them first");
        }

        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(token.getSessionId(), tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Session not found: " + token.getSessionId()));

        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        token.setStatus(QueueTokenStatus.IN_CONSULTATION);
        token.setCalledAt(nowZoned.toLocalDateTime());
        token.setUpdatedBy(actorId);
        tokenRepository.save(token);

        recordEvent(tenantId, token.getId(), token.getSessionId(), "CALLED",
                QueueTokenStatus.WAITING.name(), QueueTokenStatus.IN_CONSULTATION.name(), actorId);

        return reloadSessionView(tenantId, session, nowZoned);
    }

    @Transactional
    public SessionQueueViewDto completeToken(Long tokenId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken token = loadTenantToken(tokenId, tenantId);
        if (token.getStatus() != QueueTokenStatus.IN_CONSULTATION) {
            throw new IllegalStateException("Only IN_CONSULTATION tokens can be completed (current status: " + token.getStatus() + ")");
        }

        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(token.getSessionId(), tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Session not found: " + token.getSessionId()));

        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        token.setStatus(QueueTokenStatus.COMPLETED);
        token.setCompletedAt(nowZoned.toLocalDateTime());
        token.setUpdatedBy(actorId);
        tokenRepository.save(token);

        recordEvent(tenantId, token.getId(), token.getSessionId(), "COMPLETED",
                QueueTokenStatus.IN_CONSULTATION.name(), QueueTokenStatus.COMPLETED.name(), actorId);

        return reloadSessionView(tenantId, session, nowZoned);
    }

    @Transactional
    public SessionQueueViewDto completeAndCallNext(Long doctorId, Long sessionId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(sessionId, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Queue session not found: " + sessionId));
        if (!session.getDoctorId().equals(doctorId)) {
            throw new IllegalArgumentException("Session does not belong to doctor " + doctorId);
        }

        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDateTime now = nowZoned.toLocalDateTime();
        List<QueueToken> sessionTokens = tokenRepository
                .findByTenantIdAndSessionIdOrderByTokenNumberAsc(tenantId, sessionId);

        for (QueueToken t : sessionTokens) {
            if (t.getStatus() == QueueTokenStatus.IN_CONSULTATION) {
                t.setStatus(QueueTokenStatus.COMPLETED);
                t.setCompletedAt(now);
                t.setUpdatedBy(actorId);
                tokenRepository.save(t);
                recordEvent(tenantId, t.getId(), sessionId, "COMPLETED",
                        QueueTokenStatus.IN_CONSULTATION.name(), QueueTokenStatus.COMPLETED.name(), actorId);
            }
        }

        Optional<QueueToken> nextWaiting = sessionTokens.stream()
                .filter(t -> t.getStatus() == QueueTokenStatus.WAITING)
                .min(Comparator.comparing(QueueToken::getTokenNumber));

        if (nextWaiting.isPresent()) {
            QueueToken next = nextWaiting.get();
            next.setStatus(QueueTokenStatus.IN_CONSULTATION);
            next.setCalledAt(now);
            next.setUpdatedBy(actorId);
            tokenRepository.save(next);
            recordEvent(tenantId, next.getId(), sessionId, "CALLED",
                    QueueTokenStatus.WAITING.name(), QueueTokenStatus.IN_CONSULTATION.name(), actorId);
        }

        return reloadSessionView(tenantId, session, nowZoned);
    }

    @Transactional
    public SessionQueueViewDto skipToken(Long tokenId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken token = loadTenantToken(tokenId, tenantId);
        if (token.getStatus() != QueueTokenStatus.WAITING && token.getStatus() != QueueTokenStatus.IN_CONSULTATION) {
            throw new IllegalStateException("Only WAITING or IN_CONSULTATION tokens can be skipped");
        }
        String prev = token.getStatus().name();
        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(token.getSessionId(), tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Session not found: " + token.getSessionId()));

        token.setStatus(QueueTokenStatus.SKIPPED);
        token.setUpdatedBy(actorId);
        tokenRepository.save(token);

        recordEvent(tenantId, token.getId(), token.getSessionId(), "SKIPPED",
                prev, QueueTokenStatus.SKIPPED.name(), actorId);

        return reloadSessionView(tenantId, session, nowInTenantZone(timezone));
    }

    @Transactional
    public SessionQueueViewDto recallToken(Long tokenId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken token = loadTenantToken(tokenId, tenantId);
        if (token.getStatus() != QueueTokenStatus.SKIPPED) {
            throw new IllegalStateException("Only SKIPPED tokens can be recalled");
        }
        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(token.getSessionId(), tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Session not found: " + token.getSessionId()));

        token.setStatus(QueueTokenStatus.WAITING);
        token.setUpdatedBy(actorId);
        tokenRepository.save(token);

        recordEvent(tenantId, token.getId(), token.getSessionId(), "RECALLED",
                QueueTokenStatus.SKIPPED.name(), QueueTokenStatus.WAITING.name(), actorId);

        return reloadSessionView(tenantId, session, nowInTenantZone(timezone));
    }

    @Transactional
    public SessionQueueViewDto cancelToken(Long tokenId, String timezone, String actorId) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken token = loadTenantToken(tokenId, tenantId);
        if (token.getStatus() != QueueTokenStatus.WAITING && token.getStatus() != QueueTokenStatus.SKIPPED) {
            throw new IllegalStateException("Only WAITING or SKIPPED tokens can be cancelled");
        }
        String prev = token.getStatus().name();
        DoctorQueueSession session = sessionRepository.findByIdAndTenantId(token.getSessionId(), tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Session not found: " + token.getSessionId()));

        token.setStatus(QueueTokenStatus.CANCELLED);
        token.setUpdatedBy(actorId);
        tokenRepository.save(token);

        recordEvent(tenantId, token.getId(), token.getSessionId(), "CANCELLED",
                prev, QueueTokenStatus.CANCELLED.name(), actorId);

        return reloadSessionView(tenantId, session, nowInTenantZone(timezone));
    }

    // ── Dashboard Summary ─────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TodaySummaryDto getTodaySummary(String timezone) {
        String tenantId = TenantContext.getCurrentTenant();
        LocalDate today = nowInTenantZone(timezone).toLocalDate();
        List<QueueToken> tokens = tokenRepository.findByTenantIdAndQueueDate(tenantId, today);

        long waiting = 0;
        long inConsult = 0;
        long completed = 0;
        long skipped = 0;
        long cancelled = 0;
        for (QueueToken t : tokens) {
            switch (t.getStatus()) {
                case WAITING -> waiting++;
                case IN_CONSULTATION -> inConsult++;
                case COMPLETED -> completed++;
                case SKIPPED -> skipped++;
                case CANCELLED -> cancelled++;
            }
        }
        return TodaySummaryDto.builder()
                .date(today)
                .timezone(resolveZone(timezone).getId())
                .total(tokens.size())
                .waiting(waiting)
                .inConsultation(inConsult)
                .completed(completed)
                .skipped(skipped)
                .cancelled(cancelled)
                .build();
    }

    // ── Public Portal Queue Queries (Zero PII) ────────────────────────────────

    private static final DateTimeFormatter HHMM_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Transactional(readOnly = true)
    public PublicDoctorStatusDto getPublicDoctorStatus(
            Long doctorId,
            int openingMinutesBefore,
            String timezone
    ) {
        return getPublicDoctorStatus(doctorId, openingMinutesBefore, timezone, false);
    }

    @Transactional(readOnly = true)
    public PublicDoctorStatusDto getPublicDoctorStatus(
            Long doctorId,
            int openingMinutesBefore,
            String timezone,
            boolean demoIgnoreHours
    ) {
        String tenantId = TenantContext.getCurrentTenant();
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();

        List<TimingEntryDto> weeklyTimings = timingRepository
                .findByTenantIdAndDoctorIdOrderByWeekdayAscStartTimeAsc(tenantId, doctorId)
                .stream()
                .filter(t -> Boolean.TRUE.equals(t.getActive()))
                .map(this::toTimingDto)
                .toList();

        DoctorTodayQueueDto todayQueue = getDoctorQueueForDate(doctorId, today, timezone);
        List<PublicSessionStatusDto> publicSessions = todayQueue.getSessions().stream()
                .map(s -> toPublicSessionStatus(s, nowTime, openingMinutesBefore, demoIgnoreHours))
                .toList();

        return PublicDoctorStatusDto.builder()
                .doctorId(doctorId)
                .date(today)
                .timezone(todayQueue.getTimezone())
                .weeklyTimings(weeklyTimings)
                .sessions(publicSessions)
                .build();
    }

    @Transactional(readOnly = true)
    public List<PublicTrackedTokenDto> trackPublicTokens(String patientUhid, String timezone) {
        String tenantId = TenantContext.getCurrentTenant();
        String normalizedUhid = patientUhid.trim().toUpperCase(Locale.ROOT);
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();

        List<QueueToken> myTokens = tokenRepository
                .findByTenantIdAndPatientUhidAndQueueDateOrderByIssuedAtDesc(tenantId, normalizedUhid, today);
        if (myTokens.isEmpty()) {
            return List.of();
        }

        // Load day tokens & session metadata once per doctor referenced by this patient today
        Map<Long, List<QueueToken>> dayTokensByDoctor = new HashMap<>();
        Map<Long, DoctorQueueSession> sessionsById = new HashMap<>();
        for (QueueToken t : myTokens) {
            dayTokensByDoctor.computeIfAbsent(t.getDoctorId(), did ->
                    tokenRepository.findByTenantIdAndDoctorIdAndQueueDateOrderBySessionIdAscTokenNumberAsc(
                            tenantId, did, today));
            if (!sessionsById.containsKey(t.getSessionId())) {
                sessionRepository.findByIdAndTenantId(t.getSessionId(), tenantId)
                        .ifPresent(s -> sessionsById.put(s.getId(), s));
            }
        }

        Map<Long, SessionQueueViewDto> sessionViews = new HashMap<>();
        for (Map.Entry<Long, DoctorQueueSession> entry : sessionsById.entrySet()) {
            DoctorQueueSession session = entry.getValue();
            List<QueueToken> docTokens = dayTokensByDoctor.getOrDefault(session.getDoctorId(), List.of());
            int docAvg = computeDoctorAvgMinutes(docTokens);
            List<QueueToken> sessionTokens = docTokens.stream()
                    .filter(tok -> tok.getSessionId().equals(session.getId()))
                    .toList();
            sessionViews.put(session.getId(),
                    buildSessionView(session, sessionTokens, docAvg, today, today, nowTime));
        }

        return myTokens.stream()
                .sorted(Comparator
                        .comparingInt((QueueToken t) -> trackSortRank(t.getStatus()))
                        .thenComparing(QueueToken::getIssuedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(t -> toPublicTrackedTokenDto(t, sessionViews.get(t.getSessionId())))
                .toList();
    }

    @Transactional
    public PublicTrackedTokenDto cancelPublicToken(Long tokenId, String patientUhid, String timezone) {
        String tenantId = TenantContext.getCurrentTenant();
        QueueToken existing = loadTenantToken(tokenId, tenantId);
        String normalizedUhid = patientUhid.trim().toUpperCase(Locale.ROOT);
        if (!existing.getPatientUhid().equalsIgnoreCase(normalizedUhid)) {
            throw new QueueAccessDeniedException("Token does not match patient");
        }
        SessionQueueViewDto updatedView = cancelToken(tokenId, timezone, "PATIENT_SELF");
        QueueToken reloaded = loadTenantToken(tokenId, tenantId);
        return toPublicTrackedTokenDto(reloaded, updatedView);
    }

    private PublicSessionStatusDto toPublicSessionStatus(
            SessionQueueViewDto view,
            LocalTime nowTime,
            int openingMinutesBefore,
            boolean demoIgnoreHours
    ) {
        boolean canIssue = true;
        String blockedReason = null;
        LocalTime opensAt = subtractMinutesClamped(view.getStartTime(), openingMinutesBefore);
        int activeCount = (view.getNowInChamber() != null ? 1 : 0)
                + (view.getWaiting() != null ? view.getWaiting().size() : 0)
                + (view.getSkipped() != null ? view.getSkipped().size() : 0);

        if (view.getStatus() == QueueSessionStatus.CLOSED) {
            canIssue = false;
            blockedReason = "Queue closed for this session";
        } else if (!demoIgnoreHours && nowTime.isAfter(view.getEndTime())) {
            canIssue = false;
            blockedReason = "Session time has ended";
        } else if (!demoIgnoreHours && nowTime.isBefore(opensAt)) {
            canIssue = false;
            blockedReason = "Tokens open at " + opensAt.format(HHMM_FMT);
        } else if (view.getMaxTokens() != null && activeCount >= view.getMaxTokens()) {
            canIssue = false;
            blockedReason = "Today's tokens are full";
        }

        return PublicSessionStatusDto.builder()
                .id(view.getId())
                .timingId(view.getTimingId())
                .label(view.getLabel())
                .startTime(view.getStartTime())
                .endTime(view.getEndTime())
                .maxTokens(view.getMaxTokens())
                .status(view.getStatus())
                .estimatedAvgMinutes(view.getEstimatedAvgMinutes())
                .nowInChamberToken(view.getNowInChamber() != null ? view.getNowInChamber().getFormattedToken() : null)
                .nextToken(view.getNext() != null ? view.getNext().getFormattedToken() : null)
                .getReadyToken(view.getGetReady() != null ? view.getGetReady().getFormattedToken() : null)
                .waitingCount(view.getWaiting() != null ? view.getWaiting().size() : 0)
                .completedCount(view.getCompletedCount() != null ? view.getCompletedCount() : 0L)
                .sessionEndedWithWaitingCount(view.getSessionEndedWithWaitingCount() != null ? view.getSessionEndedWithWaitingCount() : 0)
                .canIssueToken(canIssue)
                .issueBlockedReason(blockedReason)
                .build();
    }

    private PublicTrackedTokenDto toPublicTrackedTokenDto(QueueToken t, SessionQueueViewDto view) {
        int patientsAhead = 0;
        if (t.getStatus() == QueueTokenStatus.WAITING && view != null) {
            int smallerWaiting = 0;
            if (view.getWaiting() != null) {
                for (QueueTokenDto w : view.getWaiting()) {
                    if (w.getTokenNumber() < t.getTokenNumber()) {
                        smallerWaiting++;
                    }
                }
            }
            patientsAhead = smallerWaiting + (view.getNowInChamber() != null ? 1 : 0);
        }
        int avgMin = view != null && view.getEstimatedAvgMinutes() != null ? view.getEstimatedAvgMinutes() : 10;
        return PublicTrackedTokenDto.builder()
                .tokenId(t.getId())
                .tokenNumber(t.getTokenNumber())
                .formattedToken(String.format("%02d", t.getTokenNumber()))
                .doctorId(t.getDoctorId())
                .doctorName(t.getDoctorName())
                .departmentId(t.getDepartmentId())
                .sessionId(t.getSessionId())
                .sessionLabel(view != null ? view.getLabel() : null)
                .sessionStartTime(view != null ? view.getStartTime() : null)
                .sessionEndTime(view != null ? view.getEndTime() : null)
                .queueDate(t.getQueueDate())
                .status(t.getStatus())
                .sessionStatus(view != null ? view.getStatus() : null)
                .nowInChamberToken(view != null && view.getNowInChamber() != null ? view.getNowInChamber().getFormattedToken() : null)
                .nextToken(view != null && view.getNext() != null ? view.getNext().getFormattedToken() : null)
                .getReadyToken(view != null && view.getGetReady() != null ? view.getGetReady().getFormattedToken() : null)
                .patientsAhead(patientsAhead)
                .estimatedWaitMinutes(patientsAhead * avgMin)
                .estimatedAvgMinutes(avgMin)
                .canCancel(t.getStatus() == QueueTokenStatus.WAITING || t.getStatus() == QueueTokenStatus.SKIPPED)
                .build();
    }

    private int trackSortRank(QueueTokenStatus status) {
        return switch (status) {
            case IN_CONSULTATION -> 0;
            case WAITING -> 1;
            case SKIPPED -> 2;
            case COMPLETED -> 3;
            case CANCELLED -> 4;
        };
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private QueueToken loadTenantToken(Long tokenId, String tenantId) {
        return tokenRepository.findByIdAndTenantId(tokenId, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException("Token not found: " + tokenId));
    }

    private void recordEvent(
            String tenantId,
            Long tokenId,
            Long sessionId,
            String action,
            String fromStatus,
            String toStatus,
            String actorId
    ) {
        eventRepository.save(QueueEvent.builder()
                .tenantId(tenantId)
                .tokenId(tokenId)
                .sessionId(sessionId)
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .byUserId(actorId)
                .build());
    }

    private SessionQueueViewDto reloadSessionView(
            String tenantId,
            DoctorQueueSession session,
            ZonedDateTime nowZoned
    ) {
        List<QueueToken> dayTokens = tokenRepository
                .findByTenantIdAndDoctorIdAndQueueDateOrderBySessionIdAscTokenNumberAsc(
                        tenantId, session.getDoctorId(), session.getQueueDate());
        int avgMin = computeDoctorAvgMinutes(dayTokens);
        List<QueueToken> sTokens = dayTokens.stream()
                .filter(t -> t.getSessionId().equals(session.getId()))
                .toList();
        return buildSessionView(session, sTokens, avgMin, session.getQueueDate(),
                nowZoned.toLocalDate(), nowZoned.toLocalTime());
    }

    private SessionQueueViewDto buildSessionView(
            DoctorQueueSession session,
            List<QueueToken> tokens,
            int doctorAvgMin,
            LocalDate targetDate,
            LocalDate today,
            LocalTime nowTime
    ) {
        LocalDateTime nowRef = LocalDateTime.of(targetDate, nowTime);
        QueueTokenDto nowInChamber = null;
        List<QueueTokenDto> waiting = new ArrayList<>();
        List<QueueTokenDto> skipped = new ArrayList<>();
        long completedCount = 0;
        long cancelledCount = 0;

        for (QueueToken t : tokens) {
            switch (t.getStatus()) {
                case IN_CONSULTATION -> nowInChamber = toTokenDto(t, session, nowRef);
                case WAITING -> waiting.add(toTokenDto(t, session, nowRef));
                case SKIPPED -> skipped.add(toTokenDto(t, session, nowRef));
                case COMPLETED -> completedCount++;
                case CANCELLED -> cancelledCount++;
            }
        }

        QueueTokenDto next = waiting.size() >= 1 ? waiting.get(0) : null;
        QueueTokenDto getReady = waiting.size() >= 2 ? waiting.get(1) : null;

        int endedWaiting = (targetDate.equals(today)
                && nowTime.isAfter(session.getEndTime())
                && session.getStatus() != QueueSessionStatus.CLOSED)
                ? waiting.size()
                : 0;

        int effectiveAvg = doctorAvgMin > 0 ? doctorAvgMin
                : (session.getAvgMinutes() != null && session.getAvgMinutes() > 0 ? session.getAvgMinutes() : 10);

        return SessionQueueViewDto.builder()
                .id(session.getId())
                .timingId(session.getTimingId())
                .label(session.getLabel())
                .startTime(session.getStartTime())
                .endTime(session.getEndTime())
                .maxTokens(session.getMaxTokens())
                .avgMinutes(session.getAvgMinutes())
                .status(session.getStatus())
                .startedAt(session.getStartedAt())
                .closedAt(session.getClosedAt())
                .estimatedAvgMinutes(effectiveAvg)
                .sessionEndedWithWaitingCount(endedWaiting)
                .nowInChamber(nowInChamber)
                .next(next)
                .getReady(getReady)
                .waiting(waiting)
                .skipped(skipped)
                .completedCount(completedCount)
                .cancelledCount(cancelledCount)
                .build();
    }

    private int computeDoctorAvgMinutes(List<QueueToken> dayTokens) {
        long sumSec = 0;
        long count = 0;
        for (QueueToken t : dayTokens) {
            if (t.getStatus() == QueueTokenStatus.COMPLETED
                    && t.getCalledAt() != null
                    && t.getCompletedAt() != null
                    && !t.getCompletedAt().isBefore(t.getCalledAt())) {
                sumSec += Duration.between(t.getCalledAt(), t.getCompletedAt()).getSeconds();
                count++;
            }
        }
        if (count == 0) return 0;
        long avgMin = Math.round((double) sumSec / (count * 60.0));
        return (int) Math.max(1L, avgMin);
    }

    private DoctorQueueSession pickBestOpenSession(
            List<DoctorQueueSession> sessions,
            LocalTime nowTime,
            int openingMinutesBefore,
            boolean demoIgnoreHours
    ) {
        DoctorQueueSession firstNonClosed = null;
        for (DoctorQueueSession s : sessions) {
            if (s.getStatus() == QueueSessionStatus.CLOSED) continue;
            if (firstNonClosed == null) firstNonClosed = s;
            if (demoIgnoreHours) {
                return s;
            }
            LocalTime opensAt = subtractMinutesClamped(s.getStartTime(), openingMinutesBefore);
            if (!nowTime.isBefore(opensAt) && !nowTime.isAfter(s.getEndTime())) {
                return s;
            }
        }
        return firstNonClosed != null ? firstNonClosed : sessions.get(0);
    }

    // ── Demo Queue Snapshot Reset ─────────────────────────────────────────────

    @Transactional
    public Map<String, Object> resetDemoQueueToday(
            DemoQueueResetRequest req,
            String timezone,
            String actorId
    ) {
        String tenantId = TenantContext.getCurrentTenant();
        ZonedDateTime nowZoned = nowInTenantZone(timezone);
        LocalDate today = nowZoned.toLocalDate();
        LocalDateTime nowDt = nowZoned.toLocalDateTime();

        List<QueueToken> existingTokens = tokenRepository.findByTenantIdAndQueueDate(tenantId, today);
        if (!existingTokens.isEmpty()) {
            List<Long> tokenIds = existingTokens.stream().map(QueueToken::getId).toList();
            eventRepository.deleteByTenantIdAndTokenIdIn(tenantId, tokenIds);
            eventRepository.flush();
        }
        tokenRepository.deleteByTenantIdAndQueueDate(tenantId, today);
        tokenRepository.flush();
        sessionRepository.deleteByTenantIdAndQueueDate(tenantId, today);
        sessionRepository.flush();

        int sessionsSeeded = 0;
        int tokensSeeded = 0;

        if (req != null && req.getDoctors() != null) {
            int weekday = today.getDayOfWeek().getValue();
            for (DemoDoctorQueueSeed docSeed : req.getDoctors()) {
                if (docSeed.getDoctorId() == null) continue;
                List<DoctorOpdTiming> dayTimings = timingRepository
                        .findByTenantIdAndDoctorIdAndWeekdayAndActiveTrueOrderByStartTimeAsc(tenantId, docSeed.getDoctorId(), weekday);
                if (dayTimings.isEmpty()) {
                    List<DoctorOpdTiming> anyTimings = timingRepository
                            .findByTenantIdAndDoctorIdAndActiveTrueOrderByWeekdayAscStartTimeAsc(tenantId, docSeed.getDoctorId());
                    if (!anyTimings.isEmpty()) {
                        dayTimings = List.of(anyTimings.get(0));
                    }
                }

                List<DoctorQueueSession> sessions = new ArrayList<>();
                if (dayTimings.isEmpty()) {
                    sessions.add(sessionRepository.saveAndFlush(DoctorQueueSession.builder()
                            .tenantId(tenantId)
                            .doctorId(docSeed.getDoctorId())
                            .queueDate(today)
                            .label(docSeed.getSessionLabel() != null ? docSeed.getSessionLabel() : "Morning OPD")
                            .startTime(LocalTime.of(10, 0))
                            .endTime(LocalTime.of(14, 0))
                            .maxTokens(25)
                            .avgMinutes(10)
                            .status(QueueSessionStatus.NOT_STARTED)
                            .build()));
                } else {
                    for (DoctorOpdTiming timing : dayTimings) {
                        sessions.add(sessionRepository.saveAndFlush(DoctorQueueSession.builder()
                                .tenantId(tenantId)
                                .doctorId(docSeed.getDoctorId())
                                .queueDate(today)
                                .timingId(timing.getId())
                                .label(timing.getLabel())
                                .startTime(timing.getStartTime())
                                .endTime(timing.getEndTime())
                                .maxTokens(timing.getMaxTokens())
                                .avgMinutes(timing.getAvgMinutes() != null ? timing.getAvgMinutes() : 10)
                                .status(QueueSessionStatus.NOT_STARTED)
                                .build()));
                    }
                }

                DoctorQueueSession targetSession = sessions.get(0);
                if (docSeed.getSessionLabel() != null) {
                    targetSession = sessions.stream()
                            .filter(s -> docSeed.getSessionLabel().equalsIgnoreCase(s.getLabel()))
                            .findFirst()
                            .orElse(sessions.get(0));
                }

                QueueSessionStatus st = docSeed.getSessionStatus() != null ? docSeed.getSessionStatus() : QueueSessionStatus.NOT_STARTED;
                targetSession.setStatus(st);
                if (st == QueueSessionStatus.RUNNING || st == QueueSessionStatus.PAUSED || st == QueueSessionStatus.CLOSED) {
                    targetSession.setStartedAt(nowDt.minusMinutes(65));
                }
                if (st == QueueSessionStatus.CLOSED) {
                    targetSession.setClosedAt(nowDt.minusMinutes(5));
                }
                sessionRepository.saveAndFlush(targetSession);
                sessionsSeeded += sessions.size();

                if (docSeed.getTokens() != null) {
                    for (DemoQueueTokenSeed tokSeed : docSeed.getTokens()) {
                        QueueTokenStatus tokStatus = tokSeed.getStatus() != null ? tokSeed.getStatus() : QueueTokenStatus.WAITING;
                        LocalDateTime issuedAt = nowDt.minusMinutes(tokSeed.getIssuedAgoMinutes() != null ? tokSeed.getIssuedAgoMinutes() : 25);
                        LocalDateTime calledAt = tokSeed.getCalledAgoMinutes() != null ? nowDt.minusMinutes(tokSeed.getCalledAgoMinutes()) : null;
                        LocalDateTime completedAt = tokSeed.getCompletedAgoMinutes() != null ? nowDt.minusMinutes(tokSeed.getCompletedAgoMinutes()) : null;

                        QueueToken tok = tokenRepository.saveAndFlush(QueueToken.builder()
                                .tenantId(tenantId)
                                .branchId(docSeed.getBranchId() != null ? docSeed.getBranchId() : "1")
                                .doctorId(docSeed.getDoctorId())
                                .doctorName(docSeed.getDoctorName())
                                .departmentId(docSeed.getDepartmentId())
                                .sessionId(targetSession.getId())
                                .patientId(tokSeed.getPatientId())
                                .patientUhid(tokSeed.getPatientUhid().trim().toUpperCase(Locale.ROOT))
                                .patientName(tokSeed.getPatientName())
                                .queueDate(today)
                                .tokenNumber(tokSeed.getTokenNumber())
                                .status(tokStatus)
                                .source(tokSeed.getSource() != null ? tokSeed.getSource() : QueueTokenSource.RECEPTION)
                                .chiefComplaint(tokSeed.getChiefComplaint())
                                .calledAt(calledAt)
                                .completedAt(completedAt)
                                .issuedBy(actorId)
                                .updatedBy(actorId)
                                .build());

                        tokenRepository.updateIssuedAt(tok.getId(), issuedAt);
                        eventRepository.save(QueueEvent.builder()
                                .tenantId(tenantId)
                                .tokenId(tok.getId())
                                .sessionId(targetSession.getId())
                                .action("ISSUED")
                                .toStatus(QueueTokenStatus.WAITING.name())
                                .byUserId(actorId)
                                .build());
                        if (tokStatus != QueueTokenStatus.WAITING) {
                            eventRepository.save(QueueEvent.builder()
                                    .tenantId(tenantId)
                                    .tokenId(tok.getId())
                                    .sessionId(targetSession.getId())
                                    .action(tokStatus.name())
                                    .fromStatus(QueueTokenStatus.WAITING.name())
                                    .toStatus(tokStatus.name())
                                    .byUserId(actorId)
                                    .build());
                        }
                        tokensSeeded += 1;
                    }
                }
            }
        }

        return Map.of(
                "date", today.toString(),
                "sessionsSeeded", sessionsSeeded,
                "tokensSeeded", tokensSeeded
        );
    }

    private LocalTime subtractMinutesClamped(LocalTime start, int minutes) {
        if (minutes <= 0) return start;
        int startMin = start.getHour() * 60 + start.getMinute();
        if (startMin <= minutes) {
            return LocalTime.MIN;
        }
        return start.minusMinutes(minutes);
    }

    private TimingEntryDto toTimingDto(DoctorOpdTiming t) {
        return TimingEntryDto.builder()
                .id(t.getId())
                .departmentId(t.getDepartmentId())
                .branchId(t.getBranchId())
                .weekday(t.getWeekday())
                .startTime(t.getStartTime())
                .endTime(t.getEndTime())
                .label(t.getLabel())
                .maxTokens(t.getMaxTokens())
                .avgMinutes(t.getAvgMinutes())
                .active(t.getActive())
                .build();
    }

    private QueueTokenDto toTokenDto(QueueToken t, DoctorQueueSession session, LocalDateTime nowRef) {
        Long waitMin = null;
        if (t.getIssuedAt() != null) {
            LocalDateTime endRef = t.getCalledAt() != null ? t.getCalledAt() : nowRef;
            if (!endRef.isBefore(t.getIssuedAt())) {
                waitMin = Duration.between(t.getIssuedAt(), endRef).toMinutes();
            }
        }
        return QueueTokenDto.builder()
                .id(t.getId())
                .tenantId(t.getTenantId())
                .branchId(t.getBranchId())
                .doctorId(t.getDoctorId())
                .doctorName(t.getDoctorName())
                .departmentId(t.getDepartmentId())
                .sessionId(t.getSessionId())
                .sessionLabel(session != null ? session.getLabel() : null)
                .sessionStartTime(session != null ? session.getStartTime() : null)
                .sessionEndTime(session != null ? session.getEndTime() : null)
                .patientId(t.getPatientId())
                .patientUhid(t.getPatientUhid())
                .patientName(t.getPatientName())
                .queueDate(t.getQueueDate())
                .tokenNumber(t.getTokenNumber())
                .formattedToken(String.format("%02d", t.getTokenNumber()))
                .status(t.getStatus())
                .source(t.getSource())
                .chiefComplaint(t.getChiefComplaint())
                .issuedAt(t.getIssuedAt())
                .calledAt(t.getCalledAt())
                .completedAt(t.getCompletedAt())
                .waitMinutes(waitMin)
                .build();
    }
}
