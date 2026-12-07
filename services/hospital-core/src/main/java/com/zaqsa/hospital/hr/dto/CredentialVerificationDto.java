package com.zaqsa.hospital.hr.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CredentialVerificationDto {
    private Long staffId;
    private String employeeCode;
    private String registrationNumber;
    private String qualification;
    private String specialization;
    private boolean verified;
    private String verificationMessage;
}
