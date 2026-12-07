package com.zaqsa.hospital.inventory.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VendorDto {
    private Long id;
    private Long tenantId;

    @NotBlank(message = "Vendor name is required")
    private String name;

    private String code;
    private String gstNumber;
    private String contactName;

    @Email(message = "Invalid contact email")
    private String contactEmail;

    private String contactPhone;
    private String address;
    private Boolean isApproved;
    private Boolean isActive;
}
