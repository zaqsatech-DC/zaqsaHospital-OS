package com.zaqsa.hospital.appointment.dto;

import com.zaqsa.hospital.appointment.entity.QueueSessionStatus;
import com.zaqsa.hospital.appointment.entity.QueueTokenSource;
import com.zaqsa.hospital.appointment.entity.QueueTokenStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class QueueDtos {

    private QueueDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimingEntryDto {
        private Long id;
        private Long departmentId;
        private String branchId;

        @NotNull(message = "Weekday is required (1=Monday .. 7=Sunday)")
        @Min(1)
        @Max(7)
        private Integer weekday;

        @NotNull(message = "Start time is required")
        private LocalTime startTime;

        @NotNull(message = "End time is required")
        private LocalTime endTime;

        @Size(max = 60)
        private String label;

        @Min(value = 1, message = "Maximum tokens must be at least 1")
        private Integer maxTokens;

        @Min(value = 1, message = "Average minutes per patient must be at least 1")
        @Max(value = 180)
        private Integer avgMinutes;

        @Builder.Default
        private Boolean active = true;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveTimingsRequest {
        @NotNull
        @Valid
        private List<TimingEntryDto> entries;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveTimingsResponse {
        private Long doctorId;
        private List<TimingEntryDto> timings;
        private List<String> warnings;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IssueTokenRequest {
        @NotNull(message = "Doctor ID is required")
        private Long doctorId;

        private String doctorName;
        private Long departmentId;
        private String branchId;
        private Long sessionId;

        @NotBlank(message = "Patient ID is required")
        private String patientId;

        @NotBlank(message = "Patient UHID is required")
        private String patientUhid;

        private String patientName;
        private QueueTokenSource source;
        private String chiefComplaint;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionStatusRequest {
        @NotNull(message = "Session ID is required")
        private Long sessionId;

        @NotNull(message = "Status is required")
        private QueueSessionStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionActionRequest {
        @NotNull(message = "Session ID is required")
        private Long sessionId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueueTokenDto {
        private Long id;
        private String tenantId;
        private String branchId;
        private Long doctorId;
        private String doctorName;
        private Long departmentId;
        private Long sessionId;
        private String sessionLabel;
        private LocalTime sessionStartTime;
        private LocalTime sessionEndTime;
        private String patientId;
        private String patientUhid;
        private String patientName;
        private LocalDate queueDate;
        private Integer tokenNumber;
        private String formattedToken;
        private QueueTokenStatus status;
        private QueueTokenSource source;
        private String chiefComplaint;
        private LocalDateTime issuedAt;
        private LocalDateTime calledAt;
        private LocalDateTime completedAt;
        private Long waitMinutes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionQueueViewDto {
        private Long id;
        private Long timingId;
        private String label;
        private LocalTime startTime;
        private LocalTime endTime;
        private Integer maxTokens;
        private Integer avgMinutes;
        private QueueSessionStatus status;
        private LocalDateTime startedAt;
        private LocalDateTime closedAt;
        private Integer estimatedAvgMinutes;
        private Integer sessionEndedWithWaitingCount;
        private QueueTokenDto nowInChamber;
        private QueueTokenDto next;
        private QueueTokenDto getReady;
        private List<QueueTokenDto> waiting;
        private List<QueueTokenDto> skipped;
        private Long completedCount;
        private Long cancelledCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DoctorTodayQueueDto {
        private Long doctorId;
        private LocalDate date;
        private String timezone;
        private List<SessionQueueViewDto> sessions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TodaySummaryDto {
        private LocalDate date;
        private String timezone;
        private long total;
        private long waiting;
        private long inConsultation;
        private long completed;
        private long skipped;
        private long cancelled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicSessionStatusDto {
        private Long id;
        private Long timingId;
        private String label;
        private LocalTime startTime;
        private LocalTime endTime;
        private Integer maxTokens;
        private QueueSessionStatus status;
        private Integer estimatedAvgMinutes;
        private String nowInChamberToken;
        private String nextToken;
        private String getReadyToken;
        private int waitingCount;
        private long completedCount;
        private int sessionEndedWithWaitingCount;
        private boolean canIssueToken;
        private String issueBlockedReason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicDoctorStatusDto {
        private Long doctorId;
        private LocalDate date;
        private String timezone;
        private List<TimingEntryDto> weeklyTimings;
        private List<PublicSessionStatusDto> sessions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicTrackRequest {
        @NotBlank(message = "Patient UHID is required")
        private String patientUhid;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicCancelRequest {
        @NotNull(message = "Token ID is required")
        private Long tokenId;

        @NotBlank(message = "Patient UHID is required")
        private String patientUhid;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicTrackedTokenDto {
        private Long tokenId;
        private Integer tokenNumber;
        private String formattedToken;
        private Long doctorId;
        private String doctorName;
        private Long departmentId;
        private Long sessionId;
        private String sessionLabel;
        private LocalTime sessionStartTime;
        private LocalTime sessionEndTime;
        private LocalDate queueDate;
        private QueueTokenStatus status;
        private QueueSessionStatus sessionStatus;
        private String nowInChamberToken;
        private String nextToken;
        private String getReadyToken;
        private int patientsAhead;
        private int estimatedWaitMinutes;
        private int estimatedAvgMinutes;
        private boolean canCancel;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DemoQueueTokenSeed {
        private Integer tokenNumber;
        private String patientId;
        private String patientUhid;
        private String patientName;
        private QueueTokenStatus status;
        private QueueTokenSource source;
        private String chiefComplaint;
        private Integer issuedAgoMinutes;
        private Integer calledAgoMinutes;
        private Integer completedAgoMinutes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DemoDoctorQueueSeed {
        private Long doctorId;
        private String doctorName;
        private Long departmentId;
        private String branchId;
        private QueueSessionStatus sessionStatus;
        private String sessionLabel;
        private List<DemoQueueTokenSeed> tokens;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DemoQueueResetRequest {
        private List<DemoDoctorQueueSeed> doctors;
    }
}
