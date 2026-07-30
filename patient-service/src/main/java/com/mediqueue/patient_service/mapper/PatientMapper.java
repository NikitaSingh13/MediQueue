package com.mediqueue.patient_service.mapper;

import com.mediqueue.patient_service.dto.request.CreatePatientRequest;
import com.mediqueue.patient_service.dto.request.UpdatePatientRequest;
import com.mediqueue.patient_service.dto.response.PatientResponse;
import com.mediqueue.patient_service.entity.Patient;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Defines MapStruct conversions between patient API models and the entity.
 * MapStruct generates type-safe mapping code during compilation.
 */
@Mapper(componentModel = "spring")
public interface PatientMapper {

    /**
     * Converts registration input while ignoring database-managed fields.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    Patient toEntity(CreatePatientRequest request);

    /**
     * Converts a patient entity into its public response model.
     */
    PatientResponse toResponse(Patient patient);

    /**
     * Copies editable values without changing identity, email, or lock data.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(UpdatePatientRequest request,
                      @MappingTarget Patient patient);
}
