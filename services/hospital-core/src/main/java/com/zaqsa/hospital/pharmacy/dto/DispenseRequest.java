package com.zaqsa.hospital.pharmacy.dto;

import jakarta.validation.constraints.Min;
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
public class DispenseRequest {

    @NotNull(message = "medicationOrderId is required")
    private Long medicationOrderId;

    private Long queueItemId;

    @NotNull(message = "quantity is required")
    @Min(value = 1, message = "quantity must be at least 1")
    private Integer quantity;

    @NotBlank(message = "batchNumber is required")
    private String batchNumber;

    private Long locationId;

    /**
     * Required when dispensing narcotic drugs (isNarcotic = true or Schedule X).
     */
    private String narcoticAuthorizationCode;

    private Long authorizedBy;

    private Long dispensedBy;

    private String notes;
}
