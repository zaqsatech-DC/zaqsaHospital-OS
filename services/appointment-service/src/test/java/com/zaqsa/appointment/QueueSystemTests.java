package com.zaqsa.appointment;

import com.zaqsa.appointment.config.TenantFilter;
import com.zaqsa.appointment.controller.QueueController;
import com.zaqsa.appointment.dto.QueueDtos.*;
import com.zaqsa.appointment.entity.QueueEvent;
import com.zaqsa.appointment.entity.QueueSessionStatus;
import com.zaqsa.appointment.entity.QueueTokenSource;
import com.zaqsa.appointment.entity.QueueTokenStatus;
import com.zaqsa.appointment.event.AppointmentEventPublisher;
import com.zaqsa.appointment.exception.AppointmentNotFoundException;
import com.zaqsa.appointment.exception.QueueAccessDeniedException;
import com.zaqsa.appointment.exception.QueueConflictException;
import com.zaqsa.appointment.repository.*;
import com.zaqsa.appointment.service.QueueService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class QueueSystemTests {

    @MockBean
    private ConnectionFactory connectionFactory;

    @MockBean
    private AppointmentEventPublisher eventPublisher;

    @Autowired
    private QueueService queueService;

    @Autowired
    private QueueController queueController;

    @Autowired
    private DoctorOpdTimingRepository timingRepository;

    @Autowired
    private DoctorQueueSessionRepository sessionRepository;

    @Autowired
    private QueueTokenRepository tokenRepository;

    @Autowired
    private QueueEventRepository eventRepository;

    private static final String TZ = "Asia/Kolkata";

    @BeforeEach
    void setup() {
        eventRepository.deleteAll();
        tokenRepository.deleteAll();
        sessionRepository.deleteAll();
        timingRepository.deleteAll();
        TenantFilter.setCurrentTenant("1");
    }

    @AfterEach
    void cleanup() {
        queueService.setClock(Clock.systemUTC());
        TenantFilter.clear();
    }

    @Test
    void numberingResetsPerDoctorAndSessionAndDeduplicatesActivePatient() throws Exception {
        // Set service clock via reflection helper isn't needed—let's keep a timing spanning full daytime around real clock
        ZonedDateTime realNow = ZonedDateTime.now(ZoneId.of(TZ));
        int weekday = realNow.getDayOfWeek().getValue();
        LocalTime start1 = realNow.toLocalTime().minusMinutes(30);
        if (realNow.toLocalTime().isBefore(LocalTime.of(0, 35))) start1 = LocalTime.of(0, 0);
        LocalTime end1 = start1.plusHours(2);
        if (end1.isBefore(start1)) end1 = LocalTime.of(23, 50);

        LocalTime start2 = end1.plusMinutes(5);
        LocalTime end2 = LocalTime.of(23, 59);
        if (!end2.isAfter(start2)) {
            start1 = LocalTime.of(0, 1);
            end1 = LocalTime.of(12, 0);
            start2 = LocalTime.of(13, 0);
            end2 = LocalTime.of(23, 59);
        }

        queueService.saveTimings(10L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(0, 1)).endTime(LocalTime.of(12, 0)).label("Morning").avgMinutes(10).active(true).build(),
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(12, 1)).endTime(LocalTime.of(23, 59)).label("Evening").avgMinutes(10).active(true).build()
        )).build(), "1", TZ);

        queueService.saveTimings(20L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(0, 1)).endTime(LocalTime.of(23, 59)).label("Full Day").avgMinutes(10).active(true).build()
        )).build(), "1", TZ);

        DoctorTodayQueueDto doc10Queue = queueService.getDoctorQueueForDate(10L, null, TZ);
        assertThat(doc10Queue.getSessions()).hasSize(2);
        Long morningId = doc10Queue.getSessions().get(0).getId();
        Long eveningId = doc10Queue.getSessions().get(1).getId();

        // Issue in whichever session is open right now via full-day session on Doctor 20, plus test morning/evening via direct clock or both sessions
        DoctorTodayQueueDto doc20Queue = queueService.getDoctorQueueForDate(20L, null, TZ);
        Long doc20SessionId = doc20Queue.getSessions().get(0).getId();

        QueueTokenDto t1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(20L).sessionId(doc20SessionId).patientId("p1").patientUhid("MUM2026000001")
                .patientName("Aarav").source(QueueTokenSource.RECEPTION).build(), 60, TZ, "1");
        QueueTokenDto t2 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(20L).sessionId(doc20SessionId).patientId("p2").patientUhid("MUM2026000002")
                .patientName("Diya").source(QueueTokenSource.SELF).build(), 60, TZ, "self");
        // Duplicate active token returns existing #1
        QueueTokenDto dup = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(20L).sessionId(doc20SessionId).patientId("p1").patientUhid("MUM2026000001")
                .patientName("Aarav").source(QueueTokenSource.RECEPTION).build(), 60, TZ, "1");

        assertThat(t1.getTokenNumber()).isEqualTo(1);
        assertThat(t1.getFormattedToken()).isEqualTo("01");
        assertThat(t2.getTokenNumber()).isEqualTo(2);
        assertThat(dup.getId()).isEqualTo(t1.getId());
        assertThat(dup.getTokenNumber()).isEqualTo(1);

        // Active session on Doctor 10 also starts cleanly at token 1 (independent queue)
        boolean inMorning = !realNow.toLocalTime().isAfter(LocalTime.of(12, 0));
        Long activeDoc10Session = inMorning ? morningId : eveningId;
        QueueTokenDto doc10T1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(10L).sessionId(activeDoc10Session).patientId("p1").patientUhid("MUM2026000001")
                .patientName("Aarav").source(QueueTokenSource.RECEPTION).build(), 60, TZ, "1");
        assertThat(doc10T1.getTokenNumber()).isEqualTo(1);
    }

    @Test
    void simultaneousRequestsIssueDistinctUniqueTokenNumbers() throws Exception {
        int weekday = ZonedDateTime.now(ZoneId.of(TZ)).getDayOfWeek().getValue();
        queueService.saveTimings(30L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder()
                        .weekday(weekday)
                        .startTime(LocalTime.of(0, 1))
                        .endTime(LocalTime.of(23, 59))
                        .label("All Day")
                        .avgMinutes(10)
                        .active(true)
                        .build()
        )).build(), "1", TZ);

        DoctorTodayQueueDto doc30 = queueService.getDoctorQueueForDate(30L, null, TZ);
        Long sessionId = doc30.getSessions().get(0).getId();

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 1; i <= threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                TenantFilter.setCurrentTenant("1");
                try {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    QueueTokenDto res = queueService.issueToken(IssueTokenRequest.builder()
                            .doctorId(30L)
                            .sessionId(sessionId)
                            .patientId("pat-" + idx)
                            .patientUhid(String.format("MUM2026%06d", idx))
                            .patientName("Patient " + idx)
                            .source(QueueTokenSource.SELF)
                            .build(), 60, TZ, "self");
                    return res.getTokenNumber();
                } finally {
                    TenantFilter.clear();
                }
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        Set<Integer> numbers = new HashSet<>();
        for (Future<Integer> f : futures) {
            numbers.add(f.get(15, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        assertThat(numbers).hasSize(threads);
        assertThat(numbers).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7, 8);
    }

    @Test
    void statusTransitionsAuditTrailAndCapacityCap() {
        int weekday = ZonedDateTime.now(ZoneId.of(TZ)).getDayOfWeek().getValue();
        queueService.saveTimings(40L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder()
                        .weekday(weekday)
                        .startTime(LocalTime.of(0, 1))
                        .endTime(LocalTime.of(23, 59))
                        .label("Morning")
                        .maxTokens(3)
                        .avgMinutes(10)
                        .active(true)
                        .build()
        )).build(), "1", TZ);

        Long sessionId = queueService.getDoctorQueueForDate(40L, null, TZ).getSessions().get(0).getId();

        SessionQueueViewDto started = queueService.updateSessionStatus(40L, sessionId, QueueSessionStatus.RUNNING, TZ, "40");
        assertThat(started.getStatus()).isEqualTo(QueueSessionStatus.RUNNING);

        QueueTokenDto t1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(40L).sessionId(sessionId).patientId("p1").patientUhid("U1").patientName("P1").build(), 60, TZ, "1");
        QueueTokenDto t2 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(40L).sessionId(sessionId).patientId("p2").patientUhid("U2").patientName("P2").build(), 60, TZ, "1");
        QueueTokenDto t3 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(40L).sessionId(sessionId).patientId("p3").patientUhid("U3").patientName("P3").build(), 60, TZ, "1");

        // 4th token blocked because maxTokens = 3
        assertThatThrownBy(() -> queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(40L).sessionId(sessionId).patientId("p4").patientUhid("U4").patientName("P4").build(), 60, TZ, "1"))
                .isInstanceOf(QueueConflictException.class)
                .hasMessageContaining("full");

        // Cannot complete before calling
        assertThatThrownBy(() -> queueService.completeToken(t1.getId(), TZ, "40"))
                .isInstanceOf(IllegalStateException.class);

        // Call t1 -> nowInChamber=1, next=2, getReady=3
        SessionQueueViewDto v1 = queueService.callToken(t1.getId(), TZ, "40");
        assertThat(v1.getNowInChamber().getTokenNumber()).isEqualTo(1);
        assertThat(v1.getNext().getTokenNumber()).isEqualTo(2);
        assertThat(v1.getGetReady().getTokenNumber()).isEqualTo(3);

        // Cannot call t2 while t1 is still in consultation
        assertThatThrownBy(() -> queueService.callToken(t2.getId(), TZ, "40"))
                .isInstanceOf(QueueConflictException.class);

        // Complete and call next -> completes 1, promotes 2
        SessionQueueViewDto v2 = queueService.completeAndCallNext(40L, sessionId, TZ, "40");
        assertThat(v2.getNowInChamber().getTokenNumber()).isEqualTo(2);
        assertThat(v2.getNext().getTokenNumber()).isEqualTo(3);
        assertThat(v2.getCompletedCount()).isEqualTo(1);

        // Skip t3 -> moves to skipped, then recall -> back to waiting, then cancel
        SessionQueueViewDto v3 = queueService.skipToken(t3.getId(), TZ, "40");
        assertThat(v3.getSkipped()).hasSize(1);
        assertThat(v3.getWaiting()).isEmpty();

        SessionQueueViewDto v4 = queueService.recallToken(t3.getId(), TZ, "40");
        assertThat(v4.getSkipped()).isEmpty();
        assertThat(v4.getWaiting()).hasSize(1);
        assertThat(v4.getWaiting().get(0).getTokenNumber()).isEqualTo(3);

        SessionQueueViewDto v5 = queueService.cancelToken(t3.getId(), TZ, "1");
        assertThat(v5.getWaiting()).isEmpty();
        assertThat(v5.getCancelledCount()).isEqualTo(1);

        List<QueueEvent> t3Events = eventRepository.findByTenantIdAndTokenIdOrderByAtAsc("1", t3.getId());
        assertThat(t3Events).extracting(QueueEvent::getAction)
                .containsExactly("ISSUED", "SKIPPED", "RECALLED", "CANCELLED");

        // Today summary aggregates correctly
        TodaySummaryDto summary = queueService.getTodaySummary(TZ);
        assertThat(summary.getTotal()).isEqualTo(3);
        assertThat(summary.getCompleted()).isEqualTo(1);
        assertThat(summary.getInConsultation()).isEqualTo(1);
        assertThat(summary.getCancelled()).isEqualTo(1);
    }

    @Test
    void tenantIsolationAndTimingGuards() {
        int weekday = ZonedDateTime.now(ZoneId.of(TZ)).getDayOfWeek().getValue();

        // Overlapping timings rejected
        assertThatThrownBy(() -> queueService.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(12, 0)).build(),
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(11, 30)).endTime(LocalTime.of(14, 0)).build()
        )).build(), "1", TZ)).isInstanceOf(QueueConflictException.class);

        // Reception cannot edit timings; wrong doctor cannot edit another doctor's timings
        assertThatThrownBy(() -> queueController.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of()).build(),
                "50", "[\"RECEPTIONIST\"]", TZ)).isInstanceOf(QueueAccessDeniedException.class);
        assertThatThrownBy(() -> queueController.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of()).build(),
                "51", "[\"DOCTOR\"]", TZ)).isInstanceOf(QueueAccessDeniedException.class);

        // Save valid timing & issue token in Tenant 1
        SaveTimingsResponse saved = queueService.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(weekday).startTime(LocalTime.of(0, 1)).endTime(LocalTime.of(23, 59)).label("OPD").active(true).build()
        )).build(), "50", TZ);
        Long timingId = saved.getTimings().get(0).getId();
        Long sessionId = queueService.getDoctorQueueForDate(50L, null, TZ).getSessions().get(0).getId();
        QueueTokenDto t1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(50L).sessionId(sessionId).patientId("p1").patientUhid("U9").patientName("P9").build(), 60, TZ, "1");

        // Deleting timing blocked when today's session already has tokens
        assertThatThrownBy(() -> queueService.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of()).build(), "50", TZ))
                .isInstanceOf(QueueConflictException.class)
                .hasMessageContaining("already has tokens");

        // Updating times warns and keeps today's copied session hours intact
        SaveTimingsResponse edited = queueService.saveTimings(50L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().id(timingId).weekday(weekday).startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(15, 0)).label("OPD").active(true).build()
        )).build(), "50", TZ);
        assertThat(edited.getWarnings()).isNotEmpty();
        assertThat(sessionRepository.findById(sessionId).orElseThrow().getStartTime()).isEqualTo(LocalTime.of(0, 1));

        // Switch to Tenant 2 — must see zero Tenant 1 timings, sessions, tokens, or summary, and cannot mutate t1
        TenantFilter.setCurrentTenant("2");
        assertThat(queueService.getTimings(50L)).isEmpty();
        assertThat(queueService.getDoctorQueueForDate(50L, null, TZ).getSessions()).isEmpty();
        assertThat(queueService.getTodaySummary(TZ).getTotal()).isZero();
        assertThatThrownBy(() -> queueService.callToken(t1.getId(), TZ, "99"))
                .isInstanceOf(AppointmentNotFoundException.class);
        assertThatThrownBy(() -> queueService.cancelToken(t1.getId(), TZ, "99"))
                .isInstanceOf(AppointmentNotFoundException.class);
    }

    @Test
    void sessionWindowOpeningEndAndOverdueWaitingWarning() {
        // Fix clock to Monday 2026-12-07 08:30 AM IST
        ZoneId zone = ZoneId.of(TZ);
        queueService.setClock(Clock.fixed(LocalDateTime.of(2026, 12, 7, 8, 30).atZone(zone).toInstant(), zone));

        queueService.saveTimings(60L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(1).startTime(LocalTime.of(10, 0)).endTime(LocalTime.of(14, 0)).label("Morning").avgMinutes(10).active(true).build(),
                TimingEntryDto.builder().weekday(1).startTime(LocalTime.of(17, 0)).endTime(LocalTime.of(20, 0)).label("Evening").avgMinutes(10).active(true).build()
        )).build(), "60", TZ);

        List<SessionQueueViewDto> sessions = queueService.getDoctorQueueForDate(60L, null, TZ).getSessions();
        assertThat(sessions).hasSize(2);
        Long morningId = sessions.get(0).getId();
        Long eveningId = sessions.get(1).getId();

        // At 08:30 AM, Morning (10:00 AM, opening 60m prior = 09:00) is not yet open
        assertThatThrownBy(() -> queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(60L).sessionId(morningId).patientId("p1").patientUhid("U100").build(), 60, TZ, "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("opens at 09:00");

        // Advance to 09:15 AM -> Morning open, Evening still closed until 16:00
        queueService.setClock(Clock.fixed(LocalDateTime.of(2026, 12, 7, 9, 15).atZone(zone).toInstant(), zone));
        QueueTokenDto m1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(60L).sessionId(morningId).patientId("p1").patientUhid("U100").build(), 60, TZ, "1");
        assertThat(m1.getTokenNumber()).isEqualTo(1);
        assertThat(m1.getSessionLabel()).isEqualTo("Morning");

        // Advance to 16:15 -> Morning time has ended with 1 waiting patient; Evening opens and starts from token 1
        queueService.setClock(Clock.fixed(LocalDateTime.of(2026, 12, 7, 16, 15).atZone(zone).toInstant(), zone));
        assertThatThrownBy(() -> queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(60L).sessionId(morningId).patientId("p2").patientUhid("U101").build(), 60, TZ, "1"))
                .isInstanceOf(QueueConflictException.class)
                .hasMessageContaining("ended");

        List<SessionQueueViewDto> lateView = queueService.getDoctorQueueForDate(60L, null, TZ).getSessions();
        assertThat(lateView.get(0).getSessionEndedWithWaitingCount()).isEqualTo(1);

        QueueTokenDto e1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(60L).sessionId(eveningId).patientId("p1").patientUhid("U100").build(), 60, TZ, "1");
        assertThat(e1.getTokenNumber()).isEqualTo(1);
        assertThat(e1.getSessionLabel()).isEqualTo("Evening");

        // Closing Evening stops further tokens
        queueService.updateSessionStatus(60L, eveningId, QueueSessionStatus.CLOSED, TZ, "60");
        assertThatThrownBy(() -> queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(60L).sessionId(eveningId).patientId("p2").patientUhid("U101").build(), 60, TZ, "1"))
                .isInstanceOf(QueueConflictException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void publicStatusTrackAndOwnershipCancel() {
        ZoneId zone = ZoneId.of(TZ);
        queueService.setClock(Clock.fixed(LocalDateTime.of(2026, 12, 7, 10, 30).atZone(zone).toInstant(), zone));

        queueService.saveTimings(70L, SaveTimingsRequest.builder().entries(List.of(
                TimingEntryDto.builder().weekday(1).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(13, 0)).label("Morning").avgMinutes(12).active(true).build()
        )).build(), "70", TZ);

        DoctorTodayQueueDto doc70 = queueService.getDoctorQueueForDate(70L, null, TZ);
        Long sessionId = doc70.getSessions().get(0).getId();
        queueService.updateSessionStatus(70L, sessionId, QueueSessionStatus.RUNNING, TZ, "70");

        QueueTokenDto t1 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(70L).doctorName("Dr. Alpha").departmentId(2L).sessionId(sessionId)
                .patientId("p1").patientUhid("U701").patientName("Secret Name 1").source(QueueTokenSource.SELF).build(), 60, TZ, "self");
        QueueTokenDto t2 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(70L).doctorName("Dr. Alpha").departmentId(2L).sessionId(sessionId)
                .patientId("p2").patientUhid("U702").patientName("Secret Name 2").source(QueueTokenSource.SELF).build(), 60, TZ, "self");
        QueueTokenDto t3 = queueService.issueToken(IssueTokenRequest.builder()
                .doctorId(70L).doctorName("Dr. Alpha").departmentId(2L).sessionId(sessionId)
                .patientId("p3").patientUhid("U703").patientName("Secret Name 3").source(QueueTokenSource.SELF).build(), 60, TZ, "self");

        queueService.callToken(t1.getId(), TZ, "70");

        // Zero-PII public status check
        PublicDoctorStatusDto status = queueService.getPublicDoctorStatus(70L, 60, TZ);
        assertThat(status.getWeeklyTimings()).hasSize(1);
        assertThat(status.getSessions()).hasSize(1);
        PublicSessionStatusDto s = status.getSessions().get(0);
        assertThat(s.getNowInChamberToken()).isEqualTo("01");
        assertThat(s.getNextToken()).isEqualTo("02");
        assertThat(s.getGetReadyToken()).isEqualTo("03");
        assertThat(s.getWaitingCount()).isEqualTo(2);
        assertThat(s.isCanIssueToken()).isTrue();

        // Track for U703: t1 in chamber + t2 waiting = 2 patients ahead
        List<PublicTrackedTokenDto> tracked = queueService.trackPublicTokens("u703", TZ);
        assertThat(tracked).hasSize(1);
        assertThat(tracked.get(0).getFormattedToken()).isEqualTo("03");
        assertThat(tracked.get(0).getNowInChamberToken()).isEqualTo("01");
        assertThat(tracked.get(0).getPatientsAhead()).isEqualTo(2);
        assertThat(tracked.get(0).isCanCancel()).isTrue();

        // Ownership guard: U702 cannot cancel U703's token
        assertThatThrownBy(() -> queueService.cancelPublicToken(t3.getId(), "U702", TZ))
                .isInstanceOf(QueueAccessDeniedException.class);

        // Matching UHID cancels cleanly
        PublicTrackedTokenDto cancelled = queueService.cancelPublicToken(t3.getId(), "U703", TZ);
        assertThat(cancelled.getStatus()).isEqualTo(QueueTokenStatus.CANCELLED);
        assertThat(cancelled.isCanCancel()).isFalse();
        assertThat(t2.getTokenNumber()).isEqualTo(2);
    }
}
