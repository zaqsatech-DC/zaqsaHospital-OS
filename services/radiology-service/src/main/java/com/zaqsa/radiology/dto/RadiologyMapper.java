package com.zaqsa.radiology.dto;

import com.zaqsa.radiology.entity.RadiologyOrder;
import com.zaqsa.radiology.entity.RadiologyReport;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RadiologyMapper {

    RadiologyOrderDto toDto(RadiologyOrder order);

    RadiologyReportDto toDto(RadiologyReport report);
}
