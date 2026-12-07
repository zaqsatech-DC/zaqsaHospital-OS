package com.zaqsa.hospital.pharmacy.dto;

import com.zaqsa.hospital.pharmacy.entity.DrugSchedule;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DrugDto {

    private Long id;
    private Long tenantId;

    @NotBlank(message = "Drug name is required")
    private String name;

    private String genericName;
    private String brandName;
    private String drugCode;
    private String category;
    private String form;
    private String strength;
    private String unit;
    private DrugSchedule schedule;
    private Boolean isNarcotic;

    @Min(value = 0, message = "Reorder level must be non-negative")
    private Integer reorderLevel;

    private Boolean isActive;
}
