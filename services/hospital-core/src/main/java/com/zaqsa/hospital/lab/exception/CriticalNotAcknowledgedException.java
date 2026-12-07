package com.zaqsa.hospital.lab.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class CriticalNotAcknowledgedException extends HospitalDomainException {
    public CriticalNotAcknowledgedException(String message) {
        super(HttpStatus.PRECONDITION_REQUIRED, "Critical Result Acknowledgement Required", "https://zaqsa.com/errors/critical-not-acknowledged", message, null);
    }
}
