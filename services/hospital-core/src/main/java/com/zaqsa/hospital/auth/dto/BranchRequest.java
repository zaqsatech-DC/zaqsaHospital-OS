package com.zaqsa.hospital.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BranchRequest {
    @NotNull
    private Long tenantId;
    @NotBlank
    private String name;
    @NotBlank
    private String code;
    private String address;
    private String city;
    private String state;
    private String pincode;
    private String phone;
    @Email
    private String email;
    private String area;
    private String imageUrl;
    private Integer bedCapacity;
    private Boolean isActive;
}
