package com.zaqsa.hospital.appointment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "doctor_queue_sessions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_doctor_session_day",
                        columnNames = {"tenant_id", "doctor_id", "queue_date", "timing_id"}
                )
        },
        indexes = {
                @Index(name = "idx_session_tenant_doc_date", columnList = "tenant_id, doctor_id, queue_date")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorQueueSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "queue_date", nullable = false)
    private LocalDate queueDate;

    @Column(name = "timing_id")
    private Long timingId;

    @Column(name = "label", length = 60)
    private String label;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "max_tokens")
    private Integer maxTokens;

    @Column(name = "avg_minutes", nullable = false)
    @Builder.Default
    private Integer avgMinutes = 10;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private QueueSessionStatus status = QueueSessionStatus.NOT_STARTED;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
