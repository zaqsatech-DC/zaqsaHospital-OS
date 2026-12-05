package com.zaqsa.appointment.mapper;

import com.zaqsa.appointment.dto.AppointmentDto;
import com.zaqsa.appointment.dto.SlotDto;
import com.zaqsa.appointment.entity.Appointment;
import com.zaqsa.appointment.entity.AppointmentSlot;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AppointmentMapper {

    @Mapping(target = "availableCapacity", expression = "java(slot.getMaxCapacity() - slot.getBookedCount())")
    SlotDto toSlotDto(AppointmentSlot slot);

    List<SlotDto> toSlotDtoList(List<AppointmentSlot> slots);

    @Mapping(source = "slot.id", target = "slotId")
    @Mapping(source = "slot.startTime", target = "startTime")
    @Mapping(source = "slot.endTime", target = "endTime")
    AppointmentDto toAppointmentDto(Appointment appointment);

    List<AppointmentDto> toAppointmentDtoList(List<Appointment> appointments);
}
