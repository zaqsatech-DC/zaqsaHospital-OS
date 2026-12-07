package com.zaqsa.hospital.pharmacy.service;

import com.zaqsa.hospital.pharmacy.config.TenantContext;
import com.zaqsa.hospital.pharmacy.dto.StockAlertDto;
import com.zaqsa.hospital.pharmacy.entity.StockItem;
import com.zaqsa.hospital.pharmacy.repository.StockItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockAlertService {

    private final StockItemRepository stockItemRepository;

    @Value("${pharmacy.alerts.expiry-warning-days:30}")
    private int expiryWarningDays;

    @Transactional(readOnly = true)
    public List<StockAlertDto> getAllAlerts() {
        Long tenantId = TenantContext.getTenantId();
        List<StockAlertDto> alerts = new ArrayList<>();
        alerts.addAll(findBelowReorderLevel(tenantId));
        alerts.addAll(findExpiringSoon(tenantId));
        return alerts;
    }

    @Transactional(readOnly = true)
    public List<StockAlertDto> findBelowReorderLevel(Long tenantId) {
        return stockItemRepository.findBelowReorderLevel(tenantId).stream()
                .map(item -> StockAlertDto.builder()
                        .alertType(StockAlertDto.AlertType.LOW_STOCK)
                        .stockItemId(item.getId())
                        .drugId(item.getDrug() != null ? item.getDrug().getId() : null)
                        .drugName(item.getDrug() != null ? item.getDrug().getName() : item.getItemName())
                        .drugCode(item.getDrug() != null ? item.getDrug().getDrugCode() : item.getItemCode())
                        .locationId(item.getLocation().getId())
                        .locationName(item.getLocation().getName())
                        .batchNumber(item.getBatchNumber())
                        .currentQuantity(item.getQuantity())
                        .reorderLevel(item.getDrug() != null ? item.getDrug().getReorderLevel() : 0)
                        .expiryDate(item.getExpiryDate())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockAlertDto> findExpiringSoon(Long tenantId) {
        LocalDate today = LocalDate.now();
        LocalDate thresholdDate = today.plusDays(expiryWarningDays);

        return stockItemRepository.findExpiringSoon(tenantId, thresholdDate).stream()
                .map(item -> {
                    long daysLeft = ChronoUnit.DAYS.between(today, item.getExpiryDate());
                    StockAlertDto.AlertType type = daysLeft <= 0
                            ? StockAlertDto.AlertType.EXPIRED
                            : StockAlertDto.AlertType.EXPIRING_SOON;
                    return StockAlertDto.builder()
                            .alertType(type)
                            .stockItemId(item.getId())
                            .drugId(item.getDrug() != null ? item.getDrug().getId() : null)
                            .drugName(item.getDrug() != null ? item.getDrug().getName() : item.getItemName())
                            .drugCode(item.getDrug() != null ? item.getDrug().getDrugCode() : item.getItemCode())
                            .locationId(item.getLocation().getId())
                            .locationName(item.getLocation().getName())
                            .batchNumber(item.getBatchNumber())
                            .currentQuantity(item.getQuantity())
                            .reorderLevel(item.getDrug() != null ? item.getDrug().getReorderLevel() : 0)
                            .expiryDate(item.getExpiryDate())
                            .daysUntilExpiry(daysLeft)
                            .build();
                })
                .toList();
    }
}
