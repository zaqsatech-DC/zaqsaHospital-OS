package com.zaqsa.hospital.ipd.service;

import com.zaqsa.hospital.ipd.config.TenantContext;
import com.zaqsa.hospital.ipd.dto.BedBoardDto;
import com.zaqsa.hospital.ipd.dto.BedDto;
import com.zaqsa.hospital.ipd.entity.Bed;
import com.zaqsa.hospital.ipd.entity.BedStatus;
import com.zaqsa.hospital.ipd.entity.Ward;
import com.zaqsa.hospital.ipd.repository.BedRepository;
import com.zaqsa.hospital.ipd.repository.WardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BedBoardService {

    private final WardRepository wardRepository;
    private final BedRepository bedRepository;
    private final BedService bedService;

    @Transactional(readOnly = true)
    public BedBoardDto getBedBoard() {
        String tenantId = TenantContext.getTenantId();
        String branchId = TenantContext.getBranchId();

        List<Ward> wards = wardRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId);
        List<Bed> allBeds = bedRepository.findByTenantIdAndIsActiveTrue(tenantId);

        Map<UUID, List<Bed>> bedsByWard = allBeds.stream()
                .collect(Collectors.groupingBy(b -> b.getWard().getId()));

        List<BedBoardDto.WardSummary> wardSummaries = wards.stream().map(ward -> {
            List<Bed> wardBeds = bedsByWard.getOrDefault(ward.getId(), List.of());
            long total = wardBeds.size();
            long available = countByStatus(wardBeds, BedStatus.AVAILABLE);
            long occupied = countByStatus(wardBeds, BedStatus.OCCUPIED);
            long reserved = countByStatus(wardBeds, BedStatus.RESERVED);
            long beingCleaned = countByStatus(wardBeds, BedStatus.BEING_CLEANED);
            long maintenance = countByStatus(wardBeds, BedStatus.MAINTENANCE);
            double occupancy = total > 0 ? Math.round((occupied * 10000.0) / total) / 100.0 : 0.0;

            List<BedDto> bedDtos = wardBeds.stream().map(bedService::toDto).toList();

            return BedBoardDto.WardSummary.builder()
                    .wardId(ward.getId())
                    .wardCode(ward.getWardCode())
                    .wardName(ward.getName())
                    .wardType(ward.getWardType())
                    .floor(ward.getFloor())
                    .totalBeds(total)
                    .available(available)
                    .occupied(occupied)
                    .reserved(reserved)
                    .beingCleaned(beingCleaned)
                    .maintenance(maintenance)
                    .occupancyPercent(occupancy)
                    .beds(bedDtos)
                    .build();
        }).toList();

        long totalBeds = allBeds.size();
        long availableBeds = countByStatus(allBeds, BedStatus.AVAILABLE);
        long occupiedBeds = countByStatus(allBeds, BedStatus.OCCUPIED);
        long reservedBeds = countByStatus(allBeds, BedStatus.RESERVED);
        long beingCleanedBeds = countByStatus(allBeds, BedStatus.BEING_CLEANED);
        long maintenanceBeds = countByStatus(allBeds, BedStatus.MAINTENANCE);
        double occupancyRate = totalBeds > 0 ? Math.round((occupiedBeds * 10000.0) / totalBeds) / 100.0 : 0.0;

        return BedBoardDto.builder()
                .tenantId(tenantId)
                .branchId(branchId)
                .totalBeds(totalBeds)
                .availableBeds(availableBeds)
                .occupiedBeds(occupiedBeds)
                .reservedBeds(reservedBeds)
                .beingCleanedBeds(beingCleanedBeds)
                .maintenanceBeds(maintenanceBeds)
                .occupancyRatePercent(occupancyRate)
                .wards(wardSummaries)
                .build();
    }

    private long countByStatus(List<Bed> beds, BedStatus status) {
        return beds.stream().filter(b -> b.getStatus() == status).count();
    }
}
