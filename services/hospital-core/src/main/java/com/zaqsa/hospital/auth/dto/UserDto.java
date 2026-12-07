package com.zaqsa.hospital.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDto {

    private Long id;
    private String uuid;
    private Long tenantId;
    private Long branchId;
    private Long departmentId;
    private String employeeId;
    private String fullName;
    private String email;
    private String phone;
    private String username;
    private Boolean mfaEnabled;
    private String status;
    private LocalDateTime lastLoginAt;
    private Set<String> roles;
    private String tenantName;
    private String plan;
    private String subscriptionStatus;
    private List<String> enabledFeatures;
}
