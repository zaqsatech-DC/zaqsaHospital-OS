package com.zaqsa.hospital.ipd.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InvalidStateTransitionException extends HospitalDomainException {
    public InvalidStateTransitionException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid State Transition", "https://zaqsa.com/errors/invalid-state-transition", message, null);
    }
}
