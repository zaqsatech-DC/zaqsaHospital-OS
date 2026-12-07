package com.zaqsa.hospital.appointment.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class AppointmentNotFoundException extends HospitalDomainException {

    public AppointmentNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "Appointment Not Found", "https://zaqsa.com/errors/not-found", message, null);
    }

    public AppointmentNotFoundException(Long id) {
        this("Appointment not found with id: " + id);
    }
}
