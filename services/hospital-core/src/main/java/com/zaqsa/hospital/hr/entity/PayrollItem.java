package com.zaqsa.hospital.hr.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "payroll_items", uniqueConstraints = {
        @UniqueConstraint(name = "uq_payroll_staff_run", columnNames = {"payroll_run_id", "staff_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payroll_run_id", nullable = false)
    private Long payrollRunId;

    @Column(name = "staff_id", nullable = false)
    private Long staffId;

    @Column(name = "basic_salary", nullable = false, precision = 12, scale = 2)
    private BigDecimal basicSalary;

    @Column(name = "allowances", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal allowances = BigDecimal.ZERO;

    @Column(name = "overtime_pay", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal overtimePay = BigDecimal.ZERO;

    @Column(name = "deductions", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column(name = "gross_pay", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossPay;

    @Column(name = "net_pay", nullable = false, precision = 12, scale = 2)
    private BigDecimal netPay;

    @Column(name = "tds", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal tds = BigDecimal.ZERO;

    @Column(name = "pf", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal pf = BigDecimal.ZERO;

    @Column(name = "esi", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal esi = BigDecimal.ZERO;

    @PrePersist
    void prePersist() {
        if (allowances == null) allowances = BigDecimal.ZERO;
        if (overtimePay == null) overtimePay = BigDecimal.ZERO;
        if (deductions == null) deductions = BigDecimal.ZERO;
        if (tds == null) tds = BigDecimal.ZERO;
        if (pf == null) pf = BigDecimal.ZERO;
        if (esi == null) esi = BigDecimal.ZERO;
    }
}
