package com.zaqsa.hospital.lab.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InvalidStateTransitionException extends HospitalDomainException {
    public InvalidStateTransitionException(String message) {
        super(HttpStatus.CONFLICT, "Invalid Lab Order State Transition", "https://zaqsa.com/errors/invalid-state-transition", message, null);
    }
}
