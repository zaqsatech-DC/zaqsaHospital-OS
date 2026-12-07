package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

public class InvalidStateTransitionException extends HospitalDomainException {

    public InvalidStateTransitionException(String message) {
        this(HttpStatus.CONFLICT, message);
    }

    public InvalidStateTransitionException(HttpStatus status, String message) {
        super(status, "Invalid State Transition", "https://zaqsa.com/errors/invalid-state-transition", message, null);
    }
}
