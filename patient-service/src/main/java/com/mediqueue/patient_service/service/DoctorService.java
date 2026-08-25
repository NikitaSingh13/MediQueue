package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.dto.request.CreateDoctorRequest;
import com.mediqueue.patient_service.dto.request.UpdateDoctorRequest;
import com.mediqueue.patient_service.dto.response.DoctorResponse;
import java.util.List;

public interface DoctorService {
    DoctorResponse createDoctor(CreateDoctorRequest request);
    DoctorResponse getDoctor(String doctorId);
    List<DoctorResponse> getAllDoctors();
    DoctorResponse updateDoctor(String doctorId, UpdateDoctorRequest request);
}
