package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

public class DomainForbiddenException extends HospitalDomainException {

    public DomainForbiddenException(String message) {
        this("Forbidden", "https://zaqsa.com/errors/forbidden", message);
    }

    public DomainForbiddenException(String title, String errorType, String message) {
        super(HttpStatus.FORBIDDEN, title, errorType, message, null);
    }
}
