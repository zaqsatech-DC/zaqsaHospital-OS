package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

public class DuplicateResourceException extends HospitalDomainException {

    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, "Duplicate Resource", "https://zaqsa.com/errors/duplicate-resource", message, null);
    }

    public DuplicateResourceException(String title, String errorType, String message, List<String> matchingIds) {
        super(
                HttpStatus.CONFLICT,
                title,
                errorType,
                message,
                matchingIds == null ? null : Map.of("matchingPatientIds", matchingIds)
        );
    }
}
