package com.zaqsa.hospital.lab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollectSampleRequest {

    /**
     * Optional manual barcode; if blank, auto-generated as LAB-{YYMMDD}-{6-digit-seq}.
     */
    private String barcode;

    @NotBlank(message = "specimenType is required")
    private String specimenType;

    private LocalDateTime collectionTime;
}
