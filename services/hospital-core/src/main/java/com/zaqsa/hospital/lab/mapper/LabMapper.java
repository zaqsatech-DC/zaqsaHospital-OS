package com.zaqsa.hospital.lab.mapper;

import com.zaqsa.hospital.lab.dto.CriticalResultDto;
import com.zaqsa.hospital.lab.dto.LabOrderDto;
import com.zaqsa.hospital.lab.dto.LabResultDto;
import com.zaqsa.hospital.lab.dto.WorklistItemDto;
import com.zaqsa.hospital.lab.entity.LabOrder;
import com.zaqsa.hospital.lab.entity.LabResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface LabMapper {

    @Mapping(target = "testId", source = "test.id")
    @Mapping(target = "testCode", source = "test.code")
    @Mapping(target = "testName", source = "test.name")
    @Mapping(target = "department", source = "test.category")
    @Mapping(target = "results", ignore = true)
    LabOrderDto toOrderDto(LabOrder order);

    @Mapping(target = "orderId", source = "order.id")
    LabResultDto toResultDto(LabResult result);

    @Mapping(target = "orderId", source = "id")
    @Mapping(target = "orderUuid", source = "uuid")
    @Mapping(target = "testCode", source = "test.code")
    @Mapping(target = "testName", source = "test.name")
    @Mapping(target = "department", source = "test.category")
    @Mapping(target = "tatHours", source = "test.tatHours")
    WorklistItemDto toWorklistItemDto(LabOrder order);

    @Mapping(target = "resultId", source = "id")
    @Mapping(target = "orderId", source = "order.id")
    @Mapping(target = "patientId", source = "order.patientId")
    @Mapping(target = "encounterId", source = "order.encounterId")
    @Mapping(target = "testCode", source = "order.test.code")
    @Mapping(target = "testName", source = "order.test.name")
    @Mapping(target = "orderedBy", source = "order.orderedBy")
    @Mapping(target = "acknowledged", expression = "java(result.getCriticalAcknowledgedAt() != null)")
    CriticalResultDto toCriticalResultDto(LabResult result);
}
