package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.BloodUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BloodUnitDto {
    private Long id;
    private String uuid;
    private Long donationId;
    private Long branchId;
    private String unitNumber;
    private BloodUnit.Component component;
    private String bloodGroup;
    private Integer volumeMl;
    private LocalDate collectionDate;
    private LocalDate expiryDate;
    private BloodUnit.Status status;
    private Long issuedTo;
    private LocalDateTime issuedAt;
}
