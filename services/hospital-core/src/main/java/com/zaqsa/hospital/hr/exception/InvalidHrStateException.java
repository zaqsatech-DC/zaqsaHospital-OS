package com.zaqsa.hospital.hr.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InvalidHrStateException extends HospitalDomainException {
    public InvalidHrStateException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid HR State", "https://zaqsa.com/errors/invalid-hr-state", message, null);
    }
}
