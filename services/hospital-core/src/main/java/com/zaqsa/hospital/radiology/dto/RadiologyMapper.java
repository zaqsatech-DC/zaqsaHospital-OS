package com.zaqsa.hospital.radiology.dto;

import com.zaqsa.hospital.radiology.entity.RadiologyOrder;
import com.zaqsa.hospital.radiology.entity.RadiologyReport;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RadiologyMapper {

    RadiologyOrderDto toDto(RadiologyOrder order);

    RadiologyReportDto toDto(RadiologyReport report);
}
