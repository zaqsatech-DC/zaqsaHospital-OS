package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardStaffRequest {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotBlank(message = "employeeCode is required")
    @Size(max = 50, message = "employeeCode must not exceed 50 characters")
    private String employeeCode;

    @Size(max = 200)
    private String designation;

    private Long departmentId;

    @NotNull(message = "employmentType is required")
    private EmploymentType employmentType;

    @NotNull(message = "joinDate is required")
    private LocalDate joinDate;

    @Size(max = 100)
    private String registrationNumber;

    @Size(max = 200)
    private String specialization;

    @Size(max = 200)
    private String qualification;

    private String documents;
}
