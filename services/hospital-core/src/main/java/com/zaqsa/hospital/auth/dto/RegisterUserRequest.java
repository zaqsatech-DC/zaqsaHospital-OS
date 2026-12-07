package com.zaqsa.hospital.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterUserRequest {

    @NotNull(message = "tenantId is required")
    private Long tenantId;

    private Long branchId;

    private Long departmentId;

    private String employeeId;

    @NotBlank(message = "fullName is required")
    @Size(max = 255)
    private String fullName;

    @Email(message = "Invalid email format")
    @Size(max = 255)
    private String email;

    @Size(max = 20)
    private String phone;

    @NotBlank(message = "username is required")
    @Size(min = 3, max = 100)
    private String username;

    @NotBlank(message = "password is required")
    @Size(min = 8, max = 128)
    private String password;

    private Set<String> roleSlugs;
}
