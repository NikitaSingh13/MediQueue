package com.mediqueue.triage_service.mapper;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.entity.Triage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface TriageMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "triageId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "priorityScore", ignore = true)
    @Mapping(target = "estimatedWaitMinutes", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    Triage toEntity(CreateTriageRequest request);

    TriageResponse toResponse(Triage triage);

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