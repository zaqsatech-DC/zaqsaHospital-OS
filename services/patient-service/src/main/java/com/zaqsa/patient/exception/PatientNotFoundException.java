package com.zaqsa.patient.exception;

import java.util.UUID;

public class PatientNotFoundException extends RuntimeException {

    public PatientNotFoundException(UUID id) {
        super("Patient not found with id: " + id);
    }

    public PatientNotFoundException(String identifier) {
        super("Patient not found: " + identifier);
    }
}
