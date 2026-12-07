package com.zaqsa.hospital.billing.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class DuplicatePaymentException extends HospitalDomainException {
    public DuplicatePaymentException(String message) {
        super(HttpStatus.CONFLICT, "Duplicate Payment", "https://zaqsa.com/errors/duplicate-payment", message, null);
    }
}
