package com.zaqsa.hospital.emr.dto;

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
public class SignNoteRequest {

    @NotNull(message = "signerId is required")
    private UUID signerId;

    @NotBlank(message = "signerRole is required")
    private String signerRole;

    /**
     * Optional base64-encoded PDF or signed document payload to archive in MinIO.
     */
    private String signedDocumentBase64;
}
