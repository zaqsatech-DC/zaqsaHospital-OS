package com.zaqsa.hospital.ipd.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class TheatreConflictException extends HospitalDomainException {
    public TheatreConflictException(String message) {
        super(HttpStatus.CONFLICT, "Operation Theatre Slot Conflict", "https://zaqsa.com/errors/theatre-conflict", message, null);
    }
}
