package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.EmploymentType;
import com.zaqsa.hospital.hr.entity.PunchType;
import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeAttendanceSummaryDto {

    private Long staffId;
    private Long userId;
    private String employeeCode;
    private String designation;
    private Long departmentId;
    private EmploymentType employmentType;
    private Boolean fingerprintEnrolled;
    private List<String> enrolledFingers;
    private String primaryBiometricToken;
    private String attendanceStatus;
    private Instant firstCheckIn;
    private Instant lastCheckOut;
    private Instant lastPunchAt;
    private PunchType lastPunchType;
    private Integer totalPunches;
    private Long workedMinutes;
}
