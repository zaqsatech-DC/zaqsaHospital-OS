package com.zaqsa.hospital.hr.mapper;

import com.zaqsa.hospital.hr.dto.*;
import com.zaqsa.hospital.hr.entity.*;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface HrMapper {

    StaffProfileDto toDto(StaffProfile entity);

    List<StaffProfileDto> toStaffDtoList(List<StaffProfile> entities);

    ShiftDto toDto(Shift entity);

    List<ShiftDto> toShiftDtoList(List<Shift> entities);

    StaffRosterDto toDto(StaffRoster entity);

    List<StaffRosterDto> toRosterDtoList(List<StaffRoster> entities);

    LeaveRequestDto toDto(LeaveRequest entity);

    List<LeaveRequestDto> toLeaveDtoList(List<LeaveRequest> entities);

    PayrollRunDto toDto(PayrollRun entity);

    PayrollItemDto toDto(PayrollItem entity);

    List<PayrollItemDto> toPayrollItemDtoList(List<PayrollItem> entities);
}
