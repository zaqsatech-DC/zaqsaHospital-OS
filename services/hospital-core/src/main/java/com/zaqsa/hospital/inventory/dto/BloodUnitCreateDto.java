package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.BloodUnit;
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
public class BloodUnitCreateDto {

    @NotNull(message = "Donation ID is required")
    private Long donationId;

    @NotNull(message = "Component is required")
    private BloodUnit.Component component;

    private String unitNumber;
    private Integer volumeMl;
    private LocalDate expiryDate;
}
