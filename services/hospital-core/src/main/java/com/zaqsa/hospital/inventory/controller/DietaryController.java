package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.DietOrderCreateDto;
import com.zaqsa.hospital.inventory.dto.DietOrderDto;
import com.zaqsa.hospital.inventory.dto.MealDeliveryCreateDto;
import com.zaqsa.hospital.inventory.dto.MealDeliveryDto;
import com.zaqsa.hospital.inventory.service.DietaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/dietary", "/inventory/dietary"})
@RequiredArgsConstructor
@Tag(name = "Dietary", description = "Patient diet orders and allergy-checked meal deliveries")
public class DietaryController {

    private final DietaryService dietaryService;

    @PostMapping("/diet-orders")
    @Operation(summary = "Create a patient diet order")
    public ResponseEntity<DietOrderDto> createDietOrder(@Valid @RequestBody DietOrderCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dietaryService.createDietOrder(dto));
    }

    @GetMapping("/diet-orders/patient/{patientId}")
    @Operation(summary = "Get diet orders for a patient")
    public ResponseEntity<List<DietOrderDto>> getPatientDietOrders(@PathVariable Long patientId) {
        return ResponseEntity.ok(dietaryService.getPatientDietOrders(patientId));
    }

    @PostMapping("/meals")
    @Operation(summary = "Schedule meal delivery with automated allergy check")
    public ResponseEntity<MealDeliveryDto> scheduleMealDelivery(@Valid @RequestBody MealDeliveryCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dietaryService.scheduleMealDelivery(dto));
    }

    @PostMapping("/meals/{id}/deliver")
    @Operation(summary = "Mark meal as delivered")
    public ResponseEntity<MealDeliveryDto> markMealDelivered(@PathVariable Long id,
                                                             @RequestParam Long deliveredBy) {
        return ResponseEntity.ok(dietaryService.markMealDelivered(id, deliveredBy));
    }

    @GetMapping("/meals/patient/{patientId}")
    @Operation(summary = "Get meal deliveries for a patient on a given date")
    public ResponseEntity<List<MealDeliveryDto>> getPatientMealDeliveries(
            @PathVariable Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(dietaryService.getPatientMealDeliveries(patientId, date));
    }
}
