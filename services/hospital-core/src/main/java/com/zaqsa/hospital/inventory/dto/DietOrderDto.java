package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.DietOrder;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DietOrderDto {
    private Long id;
    private Long patientId;
    private Long encounterId;
    private Long admissionId;
    private String dietType;
    private String restrictions;
    private String allergies;
    private Long orderedBy;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private DietOrder.Status status;
}
