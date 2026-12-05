package com.zaqsa.hr.service;

import com.zaqsa.hr.config.TenantContext;
import com.zaqsa.hr.dto.PayrollItemDto;
import com.zaqsa.hr.dto.PayrollRunDto;
import com.zaqsa.hr.dto.PayrollRunRequest;
import com.zaqsa.hr.entity.PayrollItem;
import com.zaqsa.hr.entity.PayrollRun;
import com.zaqsa.hr.entity.PayrollStatus;
import com.zaqsa.hr.entity.StaffProfile;
import com.zaqsa.hr.exception.DuplicateResourceException;
import com.zaqsa.hr.exception.InvalidHrStateException;
import com.zaqsa.hr.exception.ResourceNotFoundException;
import com.zaqsa.hr.exception.UnauthorizedSalaryAccessException;
import com.zaqsa.hr.mapper.HrMapper;
import com.zaqsa.hr.repository.PayrollItemRepository;
import com.zaqsa.hr.repository.PayrollRunRepository;
import com.zaqsa.hr.repository.StaffProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayrollService {

    private static final Set<String> PAYROLL_ADMIN_ROLES = Set.of(
            "HR", "HR_ADMIN", "FINANCE_ADMIN", "PAYROLL_ADMIN", "HOSPITAL_ADMIN", "SUPER_ADMIN"
    );

    private static final BigDecimal PF_RATE = new BigDecimal("0.12");
    private static final BigDecimal ESI_RATE = new BigDecimal("0.0075");
    private static final BigDecimal ESI_THRESHOLD = new BigDecimal("21000.00");
    private static final BigDecimal TDS_RATE = new BigDecimal("0.10");
    private static final BigDecimal TDS_THRESHOLD = new BigDecimal("50000.00");

    private final PayrollRunRepository payrollRunRepository;
    private final PayrollItemRepository payrollItemRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final HrMapper hrMapper;
    private final RabbitTemplate rabbitTemplate;

    @Value("${hr.rabbitmq.exchange:zaqsa.hr.exchange}")
    private String hrExchange;

    @Value("${hr.rabbitmq.payroll-disbursed-routing-key:hr.payroll.disbursed}")
    private String payrollDisbursedRoutingKey;

    @Transactional
    public PayrollRunDto runPayroll(PayrollRunRequest request) {
        requirePayrollAdminRole();
        Long tenantId = TenantContext.getTenantId();
        Long runBy = TenantContext.getUserId();
        if (runBy == null) {
            throw new IllegalArgumentException("Missing X-User-Id header for payroll run");
        }

        if (payrollRunRepository.findByTenantIdAndPeriodYearAndPeriodMonth(
                tenantId, request.getPeriodYear(), request.getPeriodMonth()).isPresent()) {
            throw new DuplicateResourceException("Payroll run already exists for "
                    + request.getPeriodYear() + "-" + request.getPeriodMonth());
        }

        PayrollRun run = PayrollRun.builder()
                .tenantId(tenantId)
                .periodMonth(request.getPeriodMonth())
                .periodYear(request.getPeriodYear())
                .status(PayrollStatus.DRAFT)
                .runBy(runBy)
                .runAt(LocalDateTime.now())
                .build();
        PayrollRun savedRun = payrollRunRepository.save(run);

        List<PayrollItem> savedItems = new ArrayList<>();
        for (PayrollRunRequest.StaffSalaryInput input : request.getItems()) {
            StaffProfile staff = staffProfileRepository.findByIdAndTenantId(input.getStaffId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + input.getStaffId()));
            if (Boolean.FALSE.equals(staff.getIsActive())) {
                throw new InvalidHrStateException("Cannot run payroll for inactive staff: " + input.getStaffId());
            }

            BigDecimal basic = scale(input.getBasicSalary());
            BigDecimal allowances = scale(input.getAllowances());
            BigDecimal overtime = scale(input.getOvertimePay());
            BigDecimal otherDeductions = scale(input.getOtherDeductions());

            BigDecimal grossPay = basic.add(allowances).add(overtime);
            BigDecimal pf = basic.multiply(PF_RATE).setScale(2, RoundingMode.HALF_UP);
            BigDecimal esi = grossPay.compareTo(ESI_THRESHOLD) <= 0
                    ? grossPay.multiply(ESI_RATE).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal tds = grossPay.compareTo(TDS_THRESHOLD) > 0
                    ? grossPay.multiply(TDS_RATE).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            BigDecimal totalDeductions = otherDeductions.add(pf).add(esi).add(tds);
            BigDecimal netPay = grossPay.subtract(totalDeductions).max(BigDecimal.ZERO);

            PayrollItem item = PayrollItem.builder()
                    .payrollRunId(savedRun.getId())
                    .staffId(staff.getId())
                    .basicSalary(basic)
                    .allowances(allowances)
                    .overtimePay(overtime)
                    .deductions(totalDeductions)
                    .grossPay(grossPay)
                    .netPay(netPay)
                    .tds(tds)
                    .pf(pf)
                    .esi(esi)
                    .build();
            savedItems.add(payrollItemRepository.save(item));
        }

        log.info("Created DRAFT payroll runId={} for {}-{} tenantId={}",
                savedRun.getId(), savedRun.getPeriodYear(), savedRun.getPeriodMonth(), tenantId);
        PayrollRunDto dto = hrMapper.toDto(savedRun);
        dto.setItems(hrMapper.toPayrollItemDtoList(savedItems));
        return dto;
    }

    @Transactional
    public PayrollRunDto approvePayroll(Long runId) {
        requirePayrollAdminRole();
        Long tenantId = TenantContext.getTenantId();
        PayrollRun run = payrollRunRepository.findByIdAndTenantId(runId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + runId));

        if (run.getStatus() != PayrollStatus.DRAFT) {
            throw new InvalidHrStateException("Only DRAFT payroll runs can be approved, current: " + run.getStatus());
        }

        run.setStatus(PayrollStatus.APPROVED);
        PayrollRun saved = payrollRunRepository.save(run);
        PayrollRunDto dto = hrMapper.toDto(saved);
        dto.setItems(hrMapper.toPayrollItemDtoList(payrollItemRepository.findAllByPayrollRunId(runId)));
        return dto;
    }

    @Transactional
    public PayrollRunDto disbursePayroll(Long runId) {
        requirePayrollAdminRole();
        Long tenantId = TenantContext.getTenantId();
        PayrollRun run = payrollRunRepository.findByIdAndTenantId(runId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + runId));

        if (run.getStatus() != PayrollStatus.APPROVED) {
            throw new InvalidHrStateException("Only APPROVED payroll runs can be disbursed, current: " + run.getStatus());
        }

        run.setStatus(PayrollStatus.DISBURSED);
        PayrollRun saved = payrollRunRepository.save(run);
        List<PayrollItem> items = payrollItemRepository.findAllByPayrollRunId(runId);

        Map<String, Object> event = Map.of(
                "eventType", "PAYROLL_DISBURSED",
                "tenantId", tenantId,
                "payrollRunId", saved.getId(),
                "periodYear", saved.getPeriodYear(),
                "periodMonth", saved.getPeriodMonth(),
                "staffCount", items.size()
        );
        try {
            rabbitTemplate.convertAndSend(hrExchange, payrollDisbursedRoutingKey, event);
        } catch (Exception ex) {
            log.warn("Failed to publish payroll disbursed event for runId={}: {}", runId, ex.getMessage());
        }

        PayrollRunDto dto = hrMapper.toDto(saved);
        dto.setItems(hrMapper.toPayrollItemDtoList(items));
        return dto;
    }

    @Transactional(readOnly = true)
    public PayrollRunDto getPayrollRun(Long runId) {
        requirePayrollAdminRole();
        Long tenantId = TenantContext.getTenantId();
        PayrollRun run = payrollRunRepository.findByIdAndTenantId(runId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + runId));

        PayrollRunDto dto = hrMapper.toDto(run);
        dto.setItems(hrMapper.toPayrollItemDtoList(payrollItemRepository.findAllByPayrollRunId(runId)));
        return dto;
    }

    @Transactional(readOnly = true)
    public List<PayrollRunDto> listPayrollRuns() {
        requirePayrollAdminRole();
        return payrollRunRepository.findAllByTenantIdOrderByPeriodYearDescPeriodMonthDesc(TenantContext.getTenantId())
                .stream()
                .map(hrMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PayrollItemDto> getStaffPayslips(Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        StaffProfile staff = staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));

        String role = TenantContext.getUserRole();
        Long currentUserId = TenantContext.getUserId();
        boolean isPayrollAdmin = role != null && PAYROLL_ADMIN_ROLES.contains(role);
        boolean isSelf = currentUserId != null && currentUserId.equals(staff.getUserId());

        if (!isPayrollAdmin && !isSelf) {
            throw new UnauthorizedSalaryAccessException(
                    "Access denied: salary records require HR/Finance/Payroll admin role or self-access");
        }

        return hrMapper.toPayrollItemDtoList(payrollItemRepository.findAllByStaffId(staffId));
    }

    private void requirePayrollAdminRole() {
        String role = TenantContext.getUserRole();
        if (role == null || !PAYROLL_ADMIN_ROLES.contains(role)) {
            throw new UnauthorizedSalaryAccessException(
                    "Access denied: role '" + role + "' is not authorized for payroll operations");
        }
    }

    private BigDecimal scale(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
