package com.zaqsa.hospital.pharmacy.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class UnauthorizedOrderException extends HospitalDomainException {
    public UnauthorizedOrderException(String message) {
        super(HttpStatus.FORBIDDEN, "Unauthorized Order / Narcotic Authorization Required", "https://zaqsa.com/errors/forbidden", message, null);
    }
}
