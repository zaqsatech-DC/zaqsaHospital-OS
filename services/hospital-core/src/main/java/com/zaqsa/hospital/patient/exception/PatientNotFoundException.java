package com.zaqsa.hospital.patient.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class PatientNotFoundException extends HospitalDomainException {

    public PatientNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Patient Not Found", "https://zaqsa.com/errors/patient-not-found", "Patient not found with id: " + id, null);
    }

    public PatientNotFoundException(String identifier) {
        super(HttpStatus.NOT_FOUND, "Patient Not Found", "https://zaqsa.com/errors/patient-not-found", "Patient not found: " + identifier, null);
    }
}
