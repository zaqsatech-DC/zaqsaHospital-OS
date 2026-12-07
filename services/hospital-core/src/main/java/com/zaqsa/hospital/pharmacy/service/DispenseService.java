package com.zaqsa.hospital.pharmacy.service;

import com.zaqsa.hospital.pharmacy.config.TenantContext;
import com.zaqsa.hospital.pharmacy.dto.*;
import com.zaqsa.hospital.pharmacy.entity.*;
import com.zaqsa.hospital.pharmacy.event.ChargeEventPublisher;
import com.zaqsa.hospital.pharmacy.event.ChargePostedEvent;
import com.zaqsa.hospital.pharmacy.exception.BatchExpiredException;
import com.zaqsa.hospital.pharmacy.exception.ResourceNotFoundException;
import com.zaqsa.hospital.pharmacy.exception.StockInsufficientException;
import com.zaqsa.hospital.pharmacy.exception.UnauthorizedOrderException;
import com.zaqsa.hospital.pharmacy.repository.DispenseQueueRepository;
import com.zaqsa.hospital.pharmacy.repository.PharmacyDispenseRepository;
import com.zaqsa.hospital.pharmacy.repository.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DispenseService {

    private final DispenseQueueRepository dispenseQueueRepository;
    private final PharmacyDispenseRepository pharmacyDispenseRepository;
    private final StockItemRepository stockItemRepository;
    private final StockService stockService;
    private final ChargeEventPublisher chargeEventPublisher;

    @Transactional(readOnly = true)
    public Page<DispenseQueueItemDto> getDispenseQueue(Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        return dispenseQueueRepository
                .findByTenantIdAndStatusOrderByIsStatDescQueuedAtAsc(tenantId, DispenseQueueStatus.PENDING, pageable)
                .map(this::toQueueDto);
    }

    @Transactional
    public DispenseResponse dispense(DispenseRequest request) {
        Long tenantId = TenantContext.getTenantId();
        Long actorId = resolveActorId(request.getDispensedBy());

        DispenseQueueItem queueItem = verifyOrder(request, tenantId);

        StockItem stockItem = resolveAndLockStockItem(request, tenantId);

        // Enforce narcotic authorization if the drug in StockItem is narcotic or Schedule X
        boolean drugIsNarcotic = Boolean.TRUE.equals(queueItem.getIsNarcotic())
                || (stockItem.getDrug() != null && (Boolean.TRUE.equals(stockItem.getDrug().getIsNarcotic())
                || stockItem.getDrug().getSchedule() == DrugSchedule.X));
        if (drugIsNarcotic && (request.getNarcoticAuthorizationCode() == null || request.getNarcoticAuthorizationCode().isBlank())) {
            throw new UnauthorizedOrderException(
                    "Narcotic authorization code is required to dispense controlled drug: " + stockItem.getItemName());
        }

        checkBatchExpiry(stockItem);

        StockItem updatedStock = updateStock(
                stockItem,
                request.getQuantity(),
                queueItem.getMedicationOrderId(),
                actorId,
                request.getNotes() != null ? request.getNotes()
                        : "Dispensed for medication order #" + queueItem.getMedicationOrderId()
        );

        PharmacyDispense dispense = PharmacyDispense.builder()
                .orderId(queueItem.getMedicationOrderId())
                .stockItem(updatedStock)
                .patientId(queueItem.getPatientId())
                .encounterId(queueItem.getEncounterId())
                .quantity(request.getQuantity())
                .dispensedBy(actorId)
                .chargePosted(false)
                .build();
        PharmacyDispense savedDispense = pharmacyDispenseRepository.save(dispense);

        queueItem.setStatus(DispenseQueueStatus.DISPENSED);
        queueItem.setDispensedAt(LocalDateTime.now());
        dispenseQueueRepository.save(queueItem);

        BigDecimal unitPrice = updatedStock.getMrp() != null ? updatedStock.getMrp() : BigDecimal.ZERO;
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(request.getQuantity()));

        postCharge(savedDispense, updatedStock, tenantId, unitPrice, totalAmount, actorId);

        savedDispense.setChargePosted(true);
        pharmacyDispenseRepository.save(savedDispense);

        log.info("Dispensed {} units of batch {} for orderId={}, dispenseId={}",
                request.getQuantity(), updatedStock.getBatchNumber(), queueItem.getMedicationOrderId(), savedDispense.getId());

        return DispenseResponse.builder()
                .dispenseId(savedDispense.getId())
                .uuid(savedDispense.getUuid())
                .orderId(savedDispense.getOrderId())
                .stockItemId(updatedStock.getId())
                .batchNumber(updatedStock.getBatchNumber())
                .patientId(savedDispense.getPatientId())
                .encounterId(savedDispense.getEncounterId())
                .quantity(savedDispense.getQuantity())
                .unitPrice(unitPrice)
                .totalAmount(totalAmount)
                .dispensedBy(savedDispense.getDispensedBy())
                .dispensedAt(savedDispense.getDispensedAt())
                .chargePosted(savedDispense.getChargePosted())
                .build();
    }

    public DispenseQueueItem verifyOrder(DispenseRequest request, Long tenantId) {
        DispenseQueueItem queueItem = dispenseQueueRepository
                .findByMedicationOrderIdAndTenantId(request.getMedicationOrderId(), tenantId)
                .or(() -> request.getQueueItemId() != null
                        ? dispenseQueueRepository.findByIdAndTenantId(request.getQueueItemId(), tenantId)
                        : java.util.Optional.empty())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Medication order not found in dispense queue: " + request.getMedicationOrderId()));

        if (queueItem.getStatus() != DispenseQueueStatus.PENDING) {
            throw new UnauthorizedOrderException(
                    "Medication order " + request.getMedicationOrderId() + " is not in PENDING status (current="
                            + queueItem.getStatus() + ")");
        }

        if (Boolean.TRUE.equals(queueItem.getIsNarcotic())
                && (request.getNarcoticAuthorizationCode() == null || request.getNarcoticAuthorizationCode().isBlank())) {
            throw new UnauthorizedOrderException(
                    "Narcotic authorization code is required for order " + request.getMedicationOrderId());
        }

        return queueItem;
    }

    public void checkBatchExpiry(StockItem stockItem) {
        if (stockItem.getExpiryDate() != null && !stockItem.getExpiryDate().isAfter(LocalDate.now())) {
            throw new BatchExpiredException(
                    String.format("Cannot dispense batch %s of %s: expired on %s",
                            stockItem.getBatchNumber(), stockItem.getItemName(), stockItem.getExpiryDate()));
        }
    }

    public StockItem updateStock(StockItem stockItem, int quantity, Long orderId, Long actorId, String notes) {
        return stockService.issueStock(
                stockItem,
                quantity,
                MovementType.ISSUE_OPD,
                "medication_order",
                orderId,
                actorId,
                notes
        );
    }

    public void postCharge(PharmacyDispense dispense,
                           StockItem stockItem,
                           Long tenantId,
                           BigDecimal unitPrice,
                           BigDecimal totalAmount,
                           Long actorId) {
        ChargePostedEvent event = ChargePostedEvent.builder()
                .eventType("CHARGE_POSTED")
                .tenantId(tenantId)
                .patientId(dispense.getPatientId())
                .encounterId(dispense.getEncounterId())
                .dispenseId(dispense.getId())
                .medicationOrderId(dispense.getOrderId())
                .serviceCode(stockItem.getItemCode() != null ? stockItem.getItemCode() : "PHARM-" + stockItem.getId())
                .description(stockItem.getItemName() + " (Batch: " + stockItem.getBatchNumber() + ")")
                .quantity(dispense.getQuantity())
                .unitPrice(unitPrice)
                .totalAmount(totalAmount)
                .postedBy(actorId)
                .postedAt(Instant.now())
                .build();

        chargeEventPublisher.publishChargePosted(event);
    }

    @Transactional
    public StockItemDto processReturn(ReturnRequest request) {
        return stockService.returnStock(
                request.getStockItemId(),
                request.getQuantity(),
                request.getDispenseId() != null ? request.getDispenseId() : request.getMedicationOrderId(),
                request.getPerformedBy(),
                request.getReason()
        );
    }

    private StockItem resolveAndLockStockItem(DispenseRequest request, Long tenantId) {
        if (request.getLocationId() != null) {
            return stockItemRepository
                    .findByBatchNumberAndLocationWithLock(request.getBatchNumber(), request.getLocationId())
                    .orElseThrow(() -> new StockInsufficientException(
                            "Batch " + request.getBatchNumber() + " not found at location " + request.getLocationId()));
        }

        List<StockItem> matches = stockItemRepository.findByBatchNumberAndTenantWithLock(request.getBatchNumber(), tenantId);
        if (matches.isEmpty()) {
            throw new StockInsufficientException("No stock found for batch: " + request.getBatchNumber());
        }
        return matches.get(0);
    }

    private Long resolveActorId(Long explicitUserId) {
        if (explicitUserId != null) {
            return explicitUserId;
        }
        Long ctxUser = TenantContext.getUserId();
        return ctxUser != null ? ctxUser : 1L;
    }

    private DispenseQueueItemDto toQueueDto(DispenseQueueItem item) {
        return DispenseQueueItemDto.builder()
                .id(item.getId())
                .medicationOrderId(item.getMedicationOrderId())
                .patientId(item.getPatientId())
                .encounterId(item.getEncounterId())
                .drugId(item.getDrugId())
                .drugCode(item.getDrugCode())
                .drugName(item.getDrugName())
                .dose(item.getDose())
                .frequency(item.getFrequency())
                .requestedQuantity(item.getRequestedQuantity())
                .isStat(item.getIsStat())
                .isNarcotic(item.getIsNarcotic())
                .orderedBy(item.getOrderedBy())
                .status(item.getStatus())
                .queuedAt(item.getQueuedAt())
                .dispensedAt(item.getDispensedAt())
                .build();
    }
}
