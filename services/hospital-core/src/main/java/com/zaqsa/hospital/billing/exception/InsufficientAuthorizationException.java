package com.zaqsa.hospital.billing.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InsufficientAuthorizationException extends HospitalDomainException {
    public InsufficientAuthorizationException(String message) {
        super(HttpStatus.FORBIDDEN, "Insufficient Authorization", "https://zaqsa.com/errors/forbidden", message, null);
    }
}
