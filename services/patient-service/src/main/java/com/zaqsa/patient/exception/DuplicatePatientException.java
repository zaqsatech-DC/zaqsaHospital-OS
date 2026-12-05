package com.zaqsa.patient.exception;

import lombok.Getter;

import java.util.List;
import java.util.UUID;

@Getter
public class DuplicatePatientException extends RuntimeException {

    private final List<UUID> matchingPatientIds;

    public DuplicatePatientException(String message, List<UUID> matchingPatientIds) {
        super(message);
        this.matchingPatientIds = matchingPatientIds;
    }
}
