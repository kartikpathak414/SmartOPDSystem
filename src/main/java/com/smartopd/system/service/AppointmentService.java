
package com.smartopd.system.service;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Patient;

import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.DepartmentRepository;
import com.smartopd.system.repository.DoctorRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Base64;
import java.util.List;

@Service
public class AppointmentService {

    private static final int MAX_TRAVEL_MINUTES = 360;
    private static final int TRAVEL_BUFFER_MINUTES = 15;

    // Temporary slot reservation duration.
    private static final int PAYMENT_RESERVATION_MINUTES = 10;

    private final AppointmentRepository appointmentRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository) {

        this.appointmentRepository = appointmentRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
    }

    // ==========================================
    // CREATE TEMPORARY APPOINTMENT RESERVATION
    // ==========================================

    @Transactional
    public Appointment reserveAppointmentSlot(
            Patient patient,
            Long departmentId,
            Long doctorId,
            LocalDate date,
            LocalTime time) {

        if (patient == null) {
            throw new SecurityException("Patient must be logged in.");
        }

        if (departmentId == null || doctorId == null) {
            throw new IllegalArgumentException(
                    "Please select a department and doctor.");
        }

        if (date == null || time == null) {
            throw new IllegalArgumentException(
                    "Appointment date and time are required.");
        }

        LocalDateTime now = LocalDateTime.now();

        if (LocalDateTime.of(date, time).isBefore(now)) {
            throw new IllegalArgumentException(
                    "Please select a future appointment date and time.");
        }

        /*
         * Lock the department first.
         *
         * All appointment reservations for doctors in this
         * department must acquire this same lock before
         * checking slot availability.
         */
        Department department = departmentRepository
                .findByIdForUpdate(departmentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Department not found."));

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor not found."));

        validateDoctorAndHospital(doctor, department);

        /*
         * Release expired reservations before checking
         * whether the requested slot is occupied.
         */
        expireReservationsLocked(now);

        boolean slotOccupied =
                appointmentRepository.existsActiveAppointmentForSlot(
                        doctorId,
                        date,
                        time,
                        now
                );

        if (slotOccupied) {
            throw new IllegalArgumentException(
                    "This appointment slot is no longer available. "
                            + "Please select another time.");
        }

        Appointment appointment = new Appointment();

        appointment.setPatient(patient);
        appointment.setDepartment(department);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(date);
        appointment.setAppointmentTime(time);

        // Payment must be completed before confirmation.
        appointment.setStatus("PENDING_PAYMENT");

        // Reserve the slot for 10 minutes.
        appointment.setPaymentExpiresAt(
                now.plusMinutes(PAYMENT_RESERVATION_MINUTES)
        );

        // QR token is generated only after verified payment.
        appointment.setQrToken(null);

        appointment.setCheckedIn(false);
        appointment.setCheckInTime(null);

        appointment.setEstimatedTravelMinutes(null);
        appointment.setSuggestedDepartureTime(null);

        appointment.setLeaveHomeAlertSent(false);
        appointment.setLeaveHomeAlertSentAt(null);

        return appointmentRepository.save(appointment);
    }

    // ==========================================
    // VALIDATE DOCTOR AND HOSPITAL
    // ==========================================

    private void validateDoctorAndHospital(
            Doctor doctor,
            Department department) {

        if (!"APPROVED".equalsIgnoreCase(doctor.getStatus())) {
            throw new SecurityException(
                    "Selected doctor is not approved.");
        }

        if (!"DOCTOR".equalsIgnoreCase(doctor.getRole())) {
            throw new SecurityException(
                    "Selected account is not a doctor.");
        }

        if (doctor.getDepartment() == null
                || !doctor.getDepartment().getId()
                .equals(department.getId())) {

            throw new SecurityException(
                    "Selected doctor does not belong to this department.");
        }

        Hospital departmentHospital = department.getHospital();
        Hospital doctorHospital = doctor.getHospital();

        if (departmentHospital == null
                || doctorHospital == null
                || !departmentHospital.getId()
                .equals(doctorHospital.getId())) {

            throw new SecurityException(
                    "Selected doctor does not belong to this hospital.");
        }

        if (!"APPROVED".equalsIgnoreCase(
                departmentHospital.getStatus())) {

            throw new SecurityException(
                    "This hospital is not approved for appointments.");
        }
    }

    // ==========================================
    // CONFIRM AFTER SERVER-SIDE PAYMENT VERIFICATION
    // ==========================================

    /*
     * IMPORTANT:
     * Only the trusted payment verification service
     * should call this method after verifying payment
     * directly with the payment gateway.
     *
     * Never call this from a patient-facing success URL.
     */
    @Transactional
    public Appointment confirmAfterVerifiedPayment(Long appointmentId) {

        Appointment appointment = appointmentRepository
                .findByIdForUpdate(appointmentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Appointment not found."));

        if (!"PENDING_PAYMENT".equalsIgnoreCase(
                appointment.getStatus())) {

            throw new IllegalStateException(
                    "Appointment is not awaiting payment.");
        }

        if (appointment.getPaymentExpiresAt() == null
                || !appointment.getPaymentExpiresAt()
                .isAfter(LocalDateTime.now())) {

            appointment.setStatus("EXPIRED");
            appointmentRepository.save(appointment);

            return appointment;
        }

        appointment.setStatus("CONFIRMED");
        appointment.setPaymentExpiresAt(null);

        // Generate QR only after verified payment.
        appointment.setQrToken(generateUniqueQrToken());

        return appointmentRepository.save(appointment);
    }

    // ==========================================
    // EXPIRE OLD PAYMENT RESERVATIONS
    // ==========================================

    @Transactional
    public int expirePendingReservations() {

        return expireReservationsLocked(LocalDateTime.now());
    }

    private int expireReservationsLocked(LocalDateTime now) {

        List<Appointment> expiredAppointments =
                appointmentRepository
                        .findExpiredPaymentReservationsForUpdate(now);

        for (Appointment appointment : expiredAppointments) {

            appointment.setStatus("EXPIRED");
            appointment.setPaymentExpiresAt(null);
        }

        appointmentRepository.saveAll(expiredAppointments);

        return expiredAppointments.size();
    }

    // ==========================================
    // LEGACY BOOKING METHOD
    // ==========================================

    /*
     * Old booking flow is disabled intentionally.
     *
     * The controller must use reserveAppointmentSlot()
     * and redirect the patient to the payment process.
     */
    @Deprecated
    @Transactional
    public Appointment bookAppointment(
            Patient patient,
            Long departmentId,
            Long doctorId,
            LocalDate date,
            LocalTime time) {

        throw new IllegalStateException(
                "The old booking flow is disabled. "
                        + "Use the payment reservation process.");
    }

    @Deprecated
    @Transactional
    public Appointment bookAppointment(
            Patient patient,
            Long departmentId,
            LocalDate date,
            LocalTime time) {

        throw new IllegalArgumentException(
                "Please select a doctor before booking an appointment.");
    }

    // ==========================================
    // UPDATE PATIENT TRAVEL DURATION
    // ==========================================

    @Transactional
    public Appointment updateTravelDuration(
            Long appointmentId,
            Patient patient,
            Integer travelMinutes) {

        if (travelMinutes == null
                || travelMinutes < 0
                || travelMinutes > MAX_TRAVEL_MINUTES) {

            throw new IllegalArgumentException(
                    "Travel duration must be between 0 and 360 minutes.");
        }

        Appointment appointment = appointmentRepository
                .findById(appointmentId)
                .orElseThrow(() ->
                        new RuntimeException("Appointment not found."));

        if (appointment.getPatient() == null
                || !appointment.getPatient().getId()
                .equals(patient.getId())) {

            throw new SecurityException(
                    "You are not authorized to update this appointment.");
        }

        if (appointment.isCheckedIn()) {
            throw new IllegalStateException(
                    "Travel details cannot be changed after check-in.");
        }

        appointment.setEstimatedTravelMinutes(travelMinutes);

        LocalDateTime appointmentDateTime = LocalDateTime.of(
                appointment.getAppointmentDate(),
                appointment.getAppointmentTime()
        );

        LocalDateTime departureTime = appointmentDateTime
                .minusMinutes(
                        travelMinutes + TRAVEL_BUFFER_MINUTES
                );

        appointment.setSuggestedDepartureTime(departureTime);

        appointment.setLeaveHomeAlertSent(false);
        appointment.setLeaveHomeAlertSentAt(null);

        return appointmentRepository.save(appointment);
    }

    // ==========================================
    // GENERATE SECURE QR TOKEN
    // ==========================================

    private String generateUniqueQrToken() {

        String token;

        do {
            byte[] randomBytes = new byte[32];
            secureRandom.nextBytes(randomBytes);

            token = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(randomBytes);

        } while (appointmentRepository.existsByQrToken(token));

        return token;
    }

    // ==========================================
    // PATIENT APPOINTMENT QUERIES
    // ==========================================

    public List<Appointment> getPatientAppointments(Patient patient) {

        return appointmentRepository.findByPatient(patient);
    }

    public Appointment getAppointmentById(Long appointmentId) {

        return appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new RuntimeException("Appointment not found."));
    }
}
