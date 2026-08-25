package com.mediqueue.patient_service.client.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter @AllArgsConstructor
public class AssignTriageDoctorRequest {
    private String doctorId;
}
