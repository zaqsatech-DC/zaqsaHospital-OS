package com.zaqsa.hospital.ipd.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "surgery_schedules", indexes = {
        @Index(name = "idx_surgery_tenant_status", columnList = "tenant_id, status"),
        @Index(name = "idx_surgery_theatre_time", columnList = "theatre_id, scheduled_start, scheduled_end"),
        @Index(name = "idx_surgery_admission", columnList = "admission_id")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurgerySchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "theatre_id", nullable = false)
    private OperationTheatre theatre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admission_id")
    private Admission admission;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "lead_surgeon_id", nullable = false)
    private UUID leadSurgeonId;

    @Column(name = "anesthesiologist_id")
    private UUID anesthesiologistId;

    @Column(name = "procedure_name", nullable = false, length = 256)
    private String procedureName;

    @Column(name = "procedure_code", length = 64)
    private String procedureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "anesthesia_type", nullable = false, length = 32)
    private AnesthesiaType anesthesiaType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private SurgeryStatus status = SurgeryStatus.SCHEDULED;

    @Column(name = "scheduled_start", nullable = false)
    private Instant scheduledStart;

    @Column(name = "scheduled_end", nullable = false)
    private Instant scheduledEnd;

    @Column(name = "actual_start")
    private Instant actualStart;

    @Column(name = "actual_end")
    private Instant actualEnd;

    // WHO Surgical Safety Checklist flags
    @Column(name = "sign_in_completed", nullable = false)
    @Builder.Default
    private Boolean signInCompleted = false;

    @Column(name = "time_out_completed", nullable = false)
    @Builder.Default
    private Boolean timeOutCompleted = false;

    @Column(name = "sign_out_completed", nullable = false)
    @Builder.Default
    private Boolean signOutCompleted = false;

    @Column(name = "checklist_completed", nullable = false)
    @Builder.Default
    private Boolean checklistCompleted = false;

    @Column(name = "checklist_verified_by", length = 64)
    private String checklistVerifiedBy;

    @Column(name = "checklist_verified_at")
    private Instant checklistVerifiedAt;

    @Column(name = "pre_op_notes", columnDefinition = "TEXT")
    private String preOpNotes;

    @Column(name = "post_op_notes", columnDefinition = "TEXT")
    private String postOpNotes;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
