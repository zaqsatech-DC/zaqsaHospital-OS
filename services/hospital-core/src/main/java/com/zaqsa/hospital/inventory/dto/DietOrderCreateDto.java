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
public class DietOrderCreateDto {

    @NotNull(message = "Patient ID is required")
    private Long patientId;

    @NotNull(message = "Encounter ID is required")
    private Long encounterId;

    private Long admissionId;

    @NotBlank(message = "Diet type is required")
    private String dietType;

    private String restrictions;
    private String allergies;

    @NotNull(message = "Ordered by user ID is required")
    private Long orderedBy;

    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
}
