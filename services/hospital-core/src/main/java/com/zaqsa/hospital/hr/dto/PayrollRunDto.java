package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.PayrollStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollRunDto {
    private Long id;
    private Long tenantId;
    private Integer periodMonth;
    private Integer periodYear;
    private PayrollStatus status;
    private Long runBy;
    private LocalDateTime runAt;
    private List<PayrollItemDto> items;
}
