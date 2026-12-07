package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.CssdCycle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CssdCycleCreateDto {

    @NotNull(message = "Branch ID is required")
    private Long branchId;

    @NotBlank(message = "Set name is required")
    private String setName;

    @NotBlank(message = "Set barcode is required")
    private String setIdBarcode;

    @NotNull(message = "Sterilization method is required")
    private CssdCycle.SterilizationMethod sterilizationMethod;

    private Long referenceProcedure;
    private Long performedBy;
}
