package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.BiometricFinger;
import com.zaqsa.hospital.hr.entity.PunchType;
import com.zaqsa.hospital.hr.entity.VerificationMethod;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BiometricPunchRequest {

    private Long staffId;

    private String employeeCode;

    private String biometricToken;

    private BiometricFinger fingerIndex;

    private PunchType punchType;

    private VerificationMethod verificationMethod;

    private String deviceId;

    private BigDecimal matchScore;

    private String remarks;
}
