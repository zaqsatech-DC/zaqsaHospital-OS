package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.BiometricFinger;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffBiometricDto {

    private Long id;
    private Long staffId;
    private String employeeCode;
    private String designation;
    private BiometricFinger fingerIndex;
    private String biometricToken;
    private String deviceId;
    private Instant enrolledAt;
    private Boolean isActive;
}
