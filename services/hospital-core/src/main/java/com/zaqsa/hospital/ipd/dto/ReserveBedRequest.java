package com.zaqsa.hospital.ipd.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveBedRequest {

    @NotNull(message = "Patient ID is required")
    private UUID patientId;

    private String reservedBy;

    @Builder.Default
    private Integer holdMinutes = 30;
}
