package com.zaqsa.hospital.radiology.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InvalidStateTransitionException extends HospitalDomainException {
    public InvalidStateTransitionException(String message) {
        super(HttpStatus.CONFLICT, "Invalid State Transition", "https://zaqsa.com/errors/invalid-state-transition", message, null);
    }
}
