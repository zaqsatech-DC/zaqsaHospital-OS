package com.zaqsa.hospital.lab.service;

import com.zaqsa.hospital.lab.config.TenantContext;
import com.zaqsa.hospital.lab.dto.AcknowledgeCriticalRequest;
import com.zaqsa.hospital.lab.dto.CriticalResultDto;
import com.zaqsa.hospital.lab.entity.LabOrder;
import com.zaqsa.hospital.lab.entity.LabResult;
import com.zaqsa.hospital.lab.event.LabEventPublisher;
import com.zaqsa.hospital.lab.exception.ResourceNotFoundException;
import com.zaqsa.hospital.lab.mapper.LabMapper;
import com.zaqsa.hospital.lab.repository.LabResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CriticalResultService {

    private final LabResultRepository labResultRepository;
    private final LabEventPublisher labEventPublisher;
    private final LabMapper labMapper;

    @Transactional(readOnly = true)
    public List<CriticalResultDto> getPendingCriticalResults() {
        Long tenantId = TenantContext.getTenantId();
        return labResultRepository.findPendingCriticalResults(tenantId)
                .stream()
                .map(labMapper::toCriticalResultDto)
                .toList();
    }

    @Transactional
    public CriticalResultDto acknowledgeCritical(Long resultId, AcknowledgeCriticalRequest request) {
        Long tenantId = TenantContext.getTenantId();
        LabResult result = labResultRepository.findByIdAndTenantId(resultId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab result not found with id=" + resultId));

        if (!Boolean.TRUE.equals(result.getIsCritical())) {
            throw new IllegalArgumentException("Lab result id=" + resultId + " is not flagged as critical");
        }

        if (result.getCriticalAcknowledgedAt() == null) {
            result.setCriticalAcknowledgedBy(request.getAcknowledgedBy());
            result.setCriticalAcknowledgedAt(LocalDateTime.now());
            result = labResultRepository.save(result);
            log.info("Critical result id={} acknowledged by clinician userId={}, tenantId={}",
                    resultId, request.getAcknowledgedBy(), tenantId);
        }

        return labMapper.toCriticalResultDto(result);
    }

    public void publishAlertEvent(LabOrder order, LabResult result) {
        labEventPublisher.publishCriticalAlert(order, result);
    }
}
