package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.BloodDonation;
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
public class BloodDonationDto {
    private Long id;
    private Long branchId;
    private String donorName;
    private String donorIdNumber;
    private String bloodGroup;
    private LocalDate donationDate;
    private Integer volumeMl;
    private BigDecimal hemoglobin;
    private Boolean isVoluntary;
    private BloodDonation.Status status;
    private Long screenedBy;
}
