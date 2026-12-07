package com.zaqsa.hospital.pharmacy.controller;

import com.zaqsa.hospital.pharmacy.dto.DrugDto;
import com.zaqsa.hospital.pharmacy.service.DrugMasterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pharmacy/drugs")
@RequiredArgsConstructor
@Tag(name = "Drug Master", description = "Formulary and drug master CRUD endpoints")
public class DrugController {

    private final DrugMasterService drugMasterService;

    @GetMapping
    @Operation(summary = "List or search active drugs for current tenant")
    public ResponseEntity<Page<DrugDto>> list(
            @RequestParam(required = false) String q,
            Pageable pageable) {
        return ResponseEntity.ok(drugMasterService.list(q, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get drug by ID")
    public ResponseEntity<DrugDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(drugMasterService.getById(id));
    }

    @PostMapping
    @Operation(summary = "Create a new drug in formulary")
    public ResponseEntity<DrugDto> create(@Valid @RequestBody DrugDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(drugMasterService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing drug")
    public ResponseEntity<DrugDto> update(@PathVariable Long id, @Valid @RequestBody DrugDto request) {
        return ResponseEntity.ok(drugMasterService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate a drug")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        drugMasterService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
