package com.zaqsa.hospital.hr.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollItemDto {
    private Long id;
    private Long payrollRunId;
    private Long staffId;
    private BigDecimal basicSalary;
    private BigDecimal allowances;
    private BigDecimal overtimePay;
    private BigDecimal deductions;
    private BigDecimal grossPay;
    private BigDecimal netPay;
    private BigDecimal tds;
    private BigDecimal pf;
    private BigDecimal esi;
}
