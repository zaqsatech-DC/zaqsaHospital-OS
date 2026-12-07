package com.zaqsa.hospital.pharmacy.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class BatchExpiredException extends HospitalDomainException {
    public BatchExpiredException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Batch Expired", "https://zaqsa.com/errors/batch-expired", message, null);
    }
}
