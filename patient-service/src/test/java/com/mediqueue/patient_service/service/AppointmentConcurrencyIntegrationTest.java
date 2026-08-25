package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.client.NotificationClient;
import com.mediqueue.patient_service.client.TriageClient;
import com.mediqueue.patient_service.client.dto.TriageAssessmentResponse;
import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.entity.Patient;
import com.mediqueue.patient_service.entity.Doctor;
import com.mediqueue.patient_service.enums.AppointmentStatus;
import com.mediqueue.patient_service.enums.Gender;
import com.mediqueue.patient_service.exception.AppointmentConflictException;
import com.mediqueue.patient_service.mapper.AppointmentMapper;
import com.mediqueue.patient_service.repository.AppointmentRepository;
import com.mediqueue.patient_service.repository.PatientRepository;
import com.mediqueue.patient_service.repository.DoctorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/** Verifies database uniqueness and JPA optimistic locking under real overlap. */
@SpringBootTest
class AppointmentConcurrencyIntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @MockitoSpyBean
    private AppointmentRepository appointmentRepository;

    @MockitoSpyBean
    private AppointmentMapper appointmentMapper;

    @MockitoBean
    private TriageClient triageClient;

    @MockitoBean
    private NotificationClient notificationClient;

    private String patientId;

    @BeforeEach
    void setUp() {
        appointmentRepository.deleteAll();
        patientRepository.deleteAll();
        doctorRepository.deleteAll();

        Patient patient = Patient.builder()
                .patientId("PAT-CONCURRENT")
                .firstName("Concurrent")
                .lastName("Patient")
                .email("concurrent@mediqueue.test")
                .phone("9888888888")
                .gender(Gender.OTHER)
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .build();
        patientId = patientRepository.saveAndFlush(patient).getPatientId();

        doctorRepository.saveAndFlush(Doctor.builder()
                .doctorId("DOC-CONCURRENT").name("Concurrent Doctor")
                .email("concurrent-doctor@mediqueue.test")
                .department("Emergency Medicine").active(true).build());
        doctorRepository.saveAndFlush(Doctor.builder()
                .doctorId("DOC-VERSION").name("Version Doctor")
                .email("version-doctor@mediqueue.test")
                .department("Emergency Medicine").active(true).build());

        when(triageClient.assessAppointment(any()))
                .thenReturn(TriageAssessmentResponse.builder()
                        .priority("HIGH")
                        .estimatedWaitTime(15)
                        .recommendedDepartment("Emergency Medicine")
                        .queuePosition(1)
                        .build());
    }

    @Test
    void concurrentCreationAllowsExactlyOneDoctorSlotBooking()
            throws Exception {
        LocalDate date = LocalDate.now().plusDays(7);
        LocalTime time = LocalTime.of(9, 0);
        CyclicBarrier availabilityBarrier = new CyclicBarrier(2);

        doAnswer(invocation -> {
            availabilityBarrier.await(10, TimeUnit.SECONDS);
            return false;
        }).when(appointmentRepository)
                .existsByDoctorIdAndAppointmentDateAndAppointmentTime(
                        anyString(), any(), any());

        CreateAppointmentRequest request = CreateAppointmentRequest.builder()
                .doctorId("DOC-CONCURRENT")
                .appointmentDate(date)
                .appointmentTime(time)
                .symptoms("Concurrent booking test")
                .build();

        List<Outcome> outcomes = runConcurrently(
                () -> appointmentService.createAppointment(patientId, request),
                () -> appointmentService.createAppointment(patientId, request));

        assertThat(outcomes).filteredOn(Outcome::succeeded).hasSize(1);
        assertThat(outcomes).filteredOn(outcome -> !outcome.succeeded())
                .singleElement()
                .satisfies(outcome -> assertThat(rootCause(outcome.failure()))
                        .isInstanceOf(AppointmentConflictException.class)
                        .hasMessage("Doctor slot is already booked."));

        long persistedForSlot = appointmentRepository.findAll().stream()
                .filter(appointment ->
                        appointment.getDoctorId().equals("DOC-CONCURRENT")
                                && appointment.getAppointmentDate().equals(date)
                                && appointment.getAppointmentTime().equals(time))
                .count();
        assertThat(persistedForSlot).isEqualTo(1);
    }

    @Test
    void concurrentUpdatesRejectTheStaleAppointmentVersion()
            throws Exception {
        AppointmentResponse created = appointmentService.createAppointment(
                patientId,
                CreateAppointmentRequest.builder()
                        .doctorId("DOC-VERSION")
                        .appointmentDate(LocalDate.now().plusDays(8))
                        .appointmentTime(LocalTime.of(10, 0))
                        .symptoms("Optimistic locking test")
                        .build());
        long originalVersion = created.getVersion();
        CyclicBarrier updateBarrier = new CyclicBarrier(2);

        doAnswer(invocation -> {
            updateBarrier.await(10, TimeUnit.SECONDS);
            invocation.callRealMethod();
            return null;
        }).when(appointmentMapper).updateEntity(any(), any());

        UpdateAppointmentRequest firstUpdate = updateRequest(
                LocalDate.now().plusDays(9), LocalTime.of(11, 0));
        UpdateAppointmentRequest secondUpdate = updateRequest(
                LocalDate.now().plusDays(10), LocalTime.of(12, 0));

        List<Outcome> outcomes = runConcurrently(
                () -> appointmentService.updateAppointment(
                        created.getAppointmentId(), firstUpdate),
                () -> appointmentService.updateAppointment(
                        created.getAppointmentId(), secondUpdate));

        assertThat(outcomes).filteredOn(Outcome::succeeded).hasSize(1);
        assertThat(outcomes).filteredOn(outcome -> !outcome.succeeded())
                .singleElement()
                .satisfies(outcome -> assertThat(rootCause(outcome.failure()))
                        .isInstanceOf(AppointmentConflictException.class)
                        .hasMessageContaining(
                                "Appointment was modified by another request"));

        AppointmentResponse stored = appointmentService
                .getAppointmentById(created.getAppointmentId());
        assertThat(stored.getVersion()).isGreaterThan(originalVersion);
        assertThat(stored.getAppointmentStatus())
                .isEqualTo(AppointmentStatus.CONFIRMED);
    }

    private UpdateAppointmentRequest updateRequest(
            LocalDate date, LocalTime time) {
        return UpdateAppointmentRequest.builder()
                .doctorId("DOC-VERSION")
                .appointmentDate(date)
                .appointmentTime(time)
                .appointmentStatus(AppointmentStatus.CONFIRMED)
                .build();
    }

    private List<Outcome> runConcurrently(
            ThrowingSupplier first,
            ThrowingSupplier second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture<Outcome> firstFuture = outcome(executor, first);
            CompletableFuture<Outcome> secondFuture = outcome(executor, second);
            return List.of(
                    firstFuture.get(20, TimeUnit.SECONDS),
                    secondFuture.get(20, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private CompletableFuture<Outcome> outcome(
            ExecutorService executor,
            ThrowingSupplier operation) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new Outcome(operation.get(), null);
            } catch (Throwable throwable) {
                return new Outcome(null, throwable);
            }
        }, executor);
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null
                && !(current instanceof AppointmentConflictException)) {
            current = current.getCause();
        }
        return current;
    }

    private record Outcome(AppointmentResponse response, Throwable failure) {
        boolean succeeded() {
            return response != null && failure == null;
        }
    }

    @FunctionalInterface
    private interface ThrowingSupplier {
        AppointmentResponse get();
    }
}
