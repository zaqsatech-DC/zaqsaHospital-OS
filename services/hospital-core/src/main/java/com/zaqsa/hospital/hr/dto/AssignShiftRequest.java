package com.zaqsa.hospital.hr.dto;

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
public class AssignShiftRequest {

    @NotNull(message = "staffId is required")
    private Long staffId;

    @NotNull(message = "shiftId is required")
    private Long shiftId;

    @NotNull(message = "rosterDate is required")
    private LocalDate rosterDate;

    private Long overrideBy;
}
