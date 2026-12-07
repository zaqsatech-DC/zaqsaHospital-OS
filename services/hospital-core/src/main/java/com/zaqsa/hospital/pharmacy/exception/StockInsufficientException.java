package com.zaqsa.hospital.pharmacy.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class StockInsufficientException extends HospitalDomainException {
    public StockInsufficientException(String message) {
        super(HttpStatus.CONFLICT, "Insufficient Stock", "https://zaqsa.com/errors/stock-insufficient", message, null);
    }
}
