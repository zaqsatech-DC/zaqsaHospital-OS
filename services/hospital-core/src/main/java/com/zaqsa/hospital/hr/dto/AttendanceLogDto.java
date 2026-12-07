package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.PunchType;
import com.zaqsa.hospital.hr.entity.VerificationMethod;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceLogDto {

    private Long id;
    private String uuid;
    private Long staffId;
    private Long biometricId;
    private String employeeCode;
    private String designation;
    private LocalDate attendanceDate;
    private PunchType punchType;
    private Instant punchedAt;
    private VerificationMethod verificationMethod;
    private String fingerIndex;
    private String deviceId;
    private BigDecimal matchScore;
    private String remarks;
}
