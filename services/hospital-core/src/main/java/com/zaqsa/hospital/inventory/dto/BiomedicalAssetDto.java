package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.BiomedicalAsset;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiomedicalAssetDto {
    private Long id;
    private String uuid;
    private Long branchId;
    private String assetName;
    private String assetCode;
    private String make;
    private String model;
    private String serialNumber;
    private String location;
    private LocalDate purchaseDate;
    private LocalDate amcExpiry;
    private BiomedicalAsset.Status status;
    private LocalDate lastCalibrated;
    private LocalDate nextCalibration;
}
