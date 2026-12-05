package com.zaqsa.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DepartmentRequest {
    @NotNull
    private Long branchId;
    @NotBlank
    private String name;
    @NotBlank
    private String code;
    @NotBlank
    private String type;
    private Long headStaffId;
    private Boolean isActive;
}
