package com.zaqsa.emr.controller;

import com.zaqsa.emr.dto.AmendNoteRequest;
import com.zaqsa.emr.dto.ClinicalNoteDto;
import com.zaqsa.emr.dto.SignNoteRequest;
import com.zaqsa.emr.service.ClinicalNoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/notes")
@RequiredArgsConstructor
@Tag(name = "Clinical Notes", description = "Clinical notes creation, digital signing, and versioned amendments")
public class ClinicalNoteController {

    private final ClinicalNoteService noteService;

    @PostMapping
    @Operation(summary = "Create a new clinical note (v1)")
    public ResponseEntity<ClinicalNoteDto> createNote(@Valid @RequestBody ClinicalNoteDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(noteService.createNote(request));
    }

    @PostMapping("/{id}/sign")
    @Operation(summary = "Digitally sign a clinical note and archive snapshot in MinIO")
    public ResponseEntity<ClinicalNoteDto> signNote(
            @PathVariable UUID id,
            @Valid @RequestBody SignNoteRequest request) {
        return ResponseEntity.ok(noteService.signNote(id, request));
    }

    @PostMapping("/{id}/amend")
    @Operation(summary = "Amend a clinical note (creates new version row, preserves audit trail)")
    public ResponseEntity<ClinicalNoteDto> amendNote(
            @PathVariable UUID id,
            @Valid @RequestBody AmendNoteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(noteService.amendNote(id, request));
    }

    @GetMapping("/encounter/{encounterId}")
    @Operation(summary = "Get current clinical notes for an encounter")
    public ResponseEntity<List<ClinicalNoteDto>> getNotesForEncounter(@PathVariable UUID encounterId) {
        return ResponseEntity.ok(noteService.getCurrentNotesForEncounter(encounterId));
    }

    @GetMapping("/group/{noteGroupId}/history")
    @Operation(summary = "Get full version history of a clinical note group")
    public ResponseEntity<List<ClinicalNoteDto>> getNoteHistory(@PathVariable UUID noteGroupId) {
        return ResponseEntity.ok(noteService.getNoteHistory(noteGroupId));
    }
}
