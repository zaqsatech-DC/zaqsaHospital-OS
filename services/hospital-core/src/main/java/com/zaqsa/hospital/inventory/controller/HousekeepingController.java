package com.zaqsa.hospital.inventory.controller;

import com.zaqsa.hospital.inventory.dto.HousekeepingTaskCreateDto;
import com.zaqsa.hospital.inventory.dto.HousekeepingTaskDto;
import com.zaqsa.hospital.inventory.entity.HousekeepingTask;
import com.zaqsa.hospital.inventory.service.HousekeepingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/housekeeping", "/inventory/housekeeping"})
@RequiredArgsConstructor
@Tag(name = "Housekeeping", description = "Bed/room cleaning tasks and bed release")
public class HousekeepingController {

    private final HousekeepingService housekeepingService;

    @PostMapping("/tasks")
    @Operation(summary = "Create a housekeeping task")
    public ResponseEntity<HousekeepingTaskDto> createTask(@Valid @RequestBody HousekeepingTaskCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(housekeepingService.createTask(dto));
    }

    @GetMapping("/tasks")
    @Operation(summary = "List housekeeping tasks for a branch")
    public ResponseEntity<List<HousekeepingTaskDto>> listTasks(@RequestParam Long branchId,
                                                               @RequestParam(required = false) HousekeepingTask.Status status) {
        return ResponseEntity.ok(housekeepingService.listTasks(branchId, status));
    }

    @PostMapping("/tasks/{id}/assign")
    @Operation(summary = "Assign housekeeping task to staff")
    public ResponseEntity<HousekeepingTaskDto> assignTask(@PathVariable Long id, @RequestParam Long staffId) {
        return ResponseEntity.ok(housekeepingService.assignTask(id, staffId));
    }

    @PostMapping("/tasks/{id}/complete")
    @Operation(summary = "Mark housekeeping cleaning as completed")
    public ResponseEntity<HousekeepingTaskDto> completeCleaning(@PathVariable Long id) {
        return ResponseEntity.ok(housekeepingService.completeCleaning(id));
    }

    @PostMapping("/tasks/{id}/inspect")
    @Operation(summary = "Inspect completed housekeeping task")
    public ResponseEntity<HousekeepingTaskDto> inspectTask(@PathVariable Long id, @RequestParam Long inspectorId) {
        return ResponseEntity.ok(housekeepingService.inspectTask(id, inspectorId));
    }

    @PostMapping("/tasks/{id}/release-bed")
    @Operation(summary = "Release inspected bed and publish RabbitMQ event")
    public ResponseEntity<HousekeepingTaskDto> releaseBed(@PathVariable Long id) {
        return ResponseEntity.ok(housekeepingService.releaseBed(id));
    }
}
