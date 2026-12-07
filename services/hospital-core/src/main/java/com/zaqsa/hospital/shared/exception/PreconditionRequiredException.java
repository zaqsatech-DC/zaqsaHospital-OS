package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

public class PreconditionRequiredException extends HospitalDomainException {

    public PreconditionRequiredException(HttpStatus status, String title, String errorType, String message) {
        super(status, title, errorType, message, null);
    }

    public PreconditionRequiredException(String message) {
        this(
                HttpStatus.PRECONDITION_REQUIRED,
                "Precondition Required",
                "https://zaqsa.com/errors/precondition-required",
                message
        );
    }
}
