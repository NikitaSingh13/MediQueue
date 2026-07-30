package com.mediqueue.patient_service.mapper;

import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.entity.Appointment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Defines MapStruct conversions between appointment API models and the entity.
 */
@Mapper(componentModel = "spring")
public interface AppointmentMapper {

    /**
     * Converts creation input while leaving generated fields to the service.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "appointmentId", ignore = true)
    @Mapping(target = "appointmentStatus", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    Appointment toEntity(CreateAppointmentRequest request);

    /**
     * Converts a persisted appointment into its API response.
     */
    @Mapping(target = "priority", ignore = true)
    @Mapping(target = "estimatedWaitTime", ignore = true)
    @Mapping(target = "recommendedDepartment", ignore = true)
    @Mapping(target = "queuePosition", ignore = true)
    AppointmentResponse toResponse(Appointment appointment);

    /**
     * Copies editable values without replacing identity or lock fields.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "appointmentId", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(UpdateAppointmentRequest request,
                      @MappingTarget Appointment appointment);
}
