package com.zaqsa.lab.service;

import com.zaqsa.lab.config.TenantContext;
import com.zaqsa.lab.dto.WorklistItemDto;
import com.zaqsa.lab.entity.LabOrderStatus;
import com.zaqsa.lab.mapper.LabMapper;
import com.zaqsa.lab.repository.LabOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WorklistService {

    private static final List<LabOrderStatus> PENDING_WORKLIST_STATUSES = List.of(
            LabOrderStatus.ORDERED,
            LabOrderStatus.SAMPLE_COLLECTED,
            LabOrderStatus.IN_PROCESS
    );

    private final LabOrderRepository labOrderRepository;
    private final LabMapper labMapper;

    @Transactional(readOnly = true)
    public List<WorklistItemDto> getPendingWorklist(String department) {
        Long tenantId = TenantContext.getTenantId();
        String deptFilter = (department != null && !department.isBlank()) ? department.trim() : null;
        return labOrderRepository.findWorklistByDepartment(tenantId, deptFilter, PENDING_WORKLIST_STATUSES)
                .stream()
                .map(labMapper::toWorklistItemDto)
                .toList();
    }
}
