package com.zaqsa.hospital.hr.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollRunRequest {

    @NotNull(message = "periodMonth is required")
    @Min(value = 1, message = "periodMonth must be between 1 and 12")
    @Max(value = 12, message = "periodMonth must be between 1 and 12")
    private Integer periodMonth;

    @NotNull(message = "periodYear is required")
    @Min(value = 2000, message = "periodYear must be >= 2000")
    private Integer periodYear;

    @NotEmpty(message = "At least one staff salary entry is required")
    @Valid
    private List<StaffSalaryInput> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StaffSalaryInput {
        @NotNull(message = "staffId is required")
        private Long staffId;

        @NotNull(message = "basicSalary is required")
        @DecimalMin(value = "0.00", message = "basicSalary must be non-negative")
        private BigDecimal basicSalary;

        @Builder.Default
        private BigDecimal allowances = BigDecimal.ZERO;

        @Builder.Default
        private BigDecimal overtimePay = BigDecimal.ZERO;

        @Builder.Default
        private BigDecimal otherDeductions = BigDecimal.ZERO;
    }
}
