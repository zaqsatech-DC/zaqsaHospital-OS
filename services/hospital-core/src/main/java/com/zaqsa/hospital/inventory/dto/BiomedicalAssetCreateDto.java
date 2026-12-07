package com.zaqsa.hospital.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiomedicalAssetCreateDto {

    @NotNull(message = "Branch ID is required")
    private Long branchId;

    @NotBlank(message = "Asset name is required")
    private String assetName;

    @NotBlank(message = "Asset code is required")
    private String assetCode;

    private String make;
    private String model;
    private String serialNumber;
    private String location;
    private LocalDate purchaseDate;
    private LocalDate amcExpiry;
    private LocalDate lastCalibrated;
    private LocalDate nextCalibration;
}
