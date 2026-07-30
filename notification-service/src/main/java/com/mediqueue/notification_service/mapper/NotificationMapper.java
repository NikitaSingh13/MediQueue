package com.mediqueue.notification_service.mapper;

import com.mediqueue.notification_service.dto.request.CreateNotificationRequest;
import com.mediqueue.notification_service.dto.request.UpdateNotificationRequest;
import com.mediqueue.notification_service.dto.response.NotificationResponse;
import com.mediqueue.notification_service.entity.Notification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Defines MapStruct conversions between notification API models and the entity.
 */
@Mapper(componentModel = "spring")
public interface NotificationMapper {

    /**
     * Converts creation input while leaving status and generated fields to the service.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "notificationId", ignore = true)
    @Mapping(target = "notificationStatus", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    Notification toEntity(CreateNotificationRequest request);

    /**
     * Converts a persisted notification into its API response.
     */
    NotificationResponse toResponse(Notification notification);

    /**
     * Copies editable values without replacing identity or persistence metadata.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "notificationId", ignore = true)
    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(UpdateNotificationRequest request,
                      @MappingTarget Notification notification);
}
