package com.mediqueue.triage_service.mapper;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.entity.Triage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Defines MapStruct conversions between triage API models and the entity.
 */
@Mapper(componentModel = "spring")
public interface TriageMapper {

    /**
     * Converts creation input while leaving calculated fields to the service.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "triageId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "priorityScore", ignore = true)
    @Mapping(target = "estimatedWaitMinutes", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    Triage toEntity(CreateTriageRequest request);

    /**
     * Converts a persisted triage into its API response.
     */
    TriageResponse toResponse(Triage triage);

    /**
     * Copies editable values without replacing identity or persistence metadata.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "triageId", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "priorityScore", ignore = true)
    @Mapping(target = "estimatedWaitMinutes", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(UpdateTriageRequest request,
                      @MappingTarget Triage triage);
}
