package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends HospitalDomainException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "Resource Not Found", "https://zaqsa.com/errors/not-found", message, null);
    }

    public ResourceNotFoundException(String title, String errorType, String message) {
        super(HttpStatus.NOT_FOUND, title, errorType, message, null);
    }
}
