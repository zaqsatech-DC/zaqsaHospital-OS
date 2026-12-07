package com.zaqsa.hospital.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Set;

@Data
public class RoleRequest {
    @NotNull
    private Long tenantId;
    @NotBlank
    private String name;
    @NotBlank
    private String slug;
    private String description;
    private Set<Long> permissionIds;
}
