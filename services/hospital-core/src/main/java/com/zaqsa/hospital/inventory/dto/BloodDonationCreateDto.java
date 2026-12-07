package com.zaqsa.hospital.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BloodDonationCreateDto {

    @NotNull(message = "Branch ID is required")
    private Long branchId;

    @NotBlank(message = "Donor name is required")
    private String donorName;

    private String donorIdNumber;

    @NotBlank(message = "Blood group is required (e.g. A+, O-)")
    private String bloodGroup;

    private LocalDate donationDate;

    @Min(value = 100, message = "Volume must be at least 100 ml")
    private Integer volumeMl;

    @DecimalMin(value = "0.0", message = "Hemoglobin must be positive")
    private BigDecimal hemoglobin;

    private Boolean isVoluntary;
    private Long screenedBy;
}
