package com.zaqsa.hospital.appointment.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class QueueConflictException extends HospitalDomainException {
    public QueueConflictException(String message) {
        super(HttpStatus.CONFLICT, "Queue Conflict", "https://zaqsa.com/errors/queue-conflict", message, null);
    }
}
