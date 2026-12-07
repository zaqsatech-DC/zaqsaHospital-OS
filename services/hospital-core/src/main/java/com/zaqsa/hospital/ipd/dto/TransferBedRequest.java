package com.zaqsa.hospital.ipd.dto;

import jakarta.validation.constraints.NotBlank;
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
public class TransferBedRequest {

    @NotNull(message = "Target bed ID is required")
    private UUID targetBedId;

    @NotBlank(message = "Transfer reason is required")
    private String reason;

    private String transferredBy;
}
