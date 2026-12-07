package com.zaqsa.hospital.patient.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
public class DuplicatePatientException extends HospitalDomainException {

    private final List<UUID> matchingPatientIds;

    public DuplicatePatientException(String message, List<UUID> matchingPatientIds) {
        super(
                HttpStatus.CONFLICT,
                "Duplicate Patient Detected",
                "https://zaqsa.com/errors/duplicate-patient",
                message,
                matchingPatientIds == null ? null : Map.of("matchingPatientIds", matchingPatientIds)
        );
        this.matchingPatientIds = matchingPatientIds;
    }
}
