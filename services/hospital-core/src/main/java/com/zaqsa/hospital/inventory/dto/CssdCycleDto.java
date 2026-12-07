package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.CssdCycle;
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
public class CssdCycleDto {
    private Long id;
    private String uuid;
    private Long branchId;
    private String setName;
    private String setIdBarcode;
    private CssdCycle.SterilizationMethod sterilizationMethod;
    private String cycleNumber;
    private String batchIndicator;
    private CssdCycle.Status status;
    private LocalDateTime collectedAt;
    private LocalDateTime sterilizedAt;
    private LocalDateTime releasedAt;
    private LocalDate expiryDate;
    private String issuedTo;
    private Long referenceProcedure;
    private Long performedBy;
}
