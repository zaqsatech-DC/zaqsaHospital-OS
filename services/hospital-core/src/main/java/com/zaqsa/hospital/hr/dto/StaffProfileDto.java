package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.EmploymentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffProfileDto {
    private Long id;
    private String uuid;
    private Long userId;
    private Long tenantId;
    private String employeeCode;
    private String designation;
    private Long departmentId;
    private EmploymentType employmentType;
    private LocalDate joinDate;
    private LocalDate exitDate;
    private String registrationNumber;
    private String specialization;
    private String qualification;
    private String documents;
    private Boolean isActive;
}
