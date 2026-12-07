package com.zaqsa.hospital.appointment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "queue_tokens",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_queue_token_num",
                        columnNames = {"tenant_id", "doctor_id", "queue_date", "session_id", "token_number"}
                )
        },
        indexes = {
                @Index(name = "idx_token_session_status", columnList = "session_id, status, token_number"),
                @Index(name = "idx_token_patient_uhid", columnList = "tenant_id, patient_uhid, queue_date")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QueueToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    @Builder.Default
    private String branchId = "1";

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "doctor_name", length = 200)
    private String doctorName;

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "patient_id", nullable = false, length = 64)
    private String patientId;

    @Column(name = "patient_uhid", nullable = false, length = 64)
    private String patientUhid;

    @Column(name = "patient_name", length = 200)
    private String patientName;

    @Column(name = "queue_date", nullable = false)
    private LocalDate queueDate;

    @Column(name = "token_number", nullable = false)
    private Integer tokenNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private QueueTokenStatus status = QueueTokenStatus.WAITING;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 32)
    @Builder.Default
    private QueueTokenSource source = QueueTokenSource.RECEPTION;

    @Column(name = "chief_complaint", columnDefinition = "TEXT")
    private String chiefComplaint;

    @CreationTimestamp
    @Column(name = "issued_at", updatable = false)
    private LocalDateTime issuedAt;

    @Column(name = "called_at")
    private LocalDateTime calledAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "issued_by", length = 100)
    private String issuedBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Version
    @Column(name = "version")
    private Long version;
}
