package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.LeaveStatus;
import com.zaqsa.hospital.hr.entity.LeaveType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveRequestDto {

    private Long id;

    @NotNull(message = "staffId is required")
    private Long staffId;

    @NotNull(message = "leaveType is required")
    private LeaveType leaveType;

    @NotNull(message = "fromDate is required")
    private LocalDate fromDate;

    @NotNull(message = "toDate is required")
    private LocalDate toDate;

    private Integer days;
    private String reason;
    private LeaveStatus status;
    private Long approvedBy;
    private LocalDateTime approvedAt;
}
