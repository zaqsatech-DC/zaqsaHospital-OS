package com.zaqsa.hospital.appointment.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class QueueAccessDeniedException extends HospitalDomainException {
    public QueueAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, "Forbidden", "https://zaqsa.com/errors/forbidden", message, null);
    }
}
