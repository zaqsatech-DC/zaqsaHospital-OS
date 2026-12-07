package com.zaqsa.hospital.auth.dto;

import lombok.Data;

@Data
public class UpdateUserRequest {
    private String fullName;
    private String email;
    private String phone;
    private String employeeId;
    private Long branchId;
    private Long departmentId;
    private String status;   // ACTIVE | INACTIVE | LOCKED
}
