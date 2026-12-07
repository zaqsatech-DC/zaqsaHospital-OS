package com.zaqsa.hospital.hr.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "payroll_runs", uniqueConstraints = {
        @UniqueConstraint(name = "uq_payroll_period", columnNames = {"tenant_id", "period_year", "period_month"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "period_month", nullable = false)
    private Integer periodMonth;

    @Column(name = "period_year", nullable = false)
    private Integer periodYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private PayrollStatus status = PayrollStatus.DRAFT;

    @Column(name = "run_by", nullable = false)
    private Long runBy;

    @Column(name = "run_at", nullable = false)
    private LocalDateTime runAt;

    @PrePersist
    void prePersist() {
        if (status == null) {
            status = PayrollStatus.DRAFT;
        }
        if (runAt == null) {
            runAt = LocalDateTime.now();
        }
    }
}
