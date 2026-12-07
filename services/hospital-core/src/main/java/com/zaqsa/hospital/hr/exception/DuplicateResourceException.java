package com.zaqsa.hospital.hr.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class DuplicateResourceException extends HospitalDomainException {
    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, "Duplicate Resource", "https://zaqsa.com/errors/duplicate-resource", message, null);
    }
}
