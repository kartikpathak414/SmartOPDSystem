
package com.smartopd.system.service;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.QueueToken;

import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.QueueTokenRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalDate;

@Service
public class QrCheckInService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final QueueTokenRepository queueTokenRepository;

    public QrCheckInService(
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            QueueTokenRepository queueTokenRepository) {

        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.queueTokenRepository = queueTokenRepository;
    }

    @Transactional
    public String checkIn(String qrToken, String staffEmail) {

        if (qrToken == null || qrToken.isBlank()) {
            throw new RuntimeException("Invalid QR code.");
        }

        // Verify the logged-in staff account.
        Doctor staff = doctorRepository.findByEmail(staffEmail)
                .orElseThrow(() ->
                        new RuntimeException("Staff account not found."));

        if (!"APPROVED".equals(staff.getStatus())) {
            throw new RuntimeException(
                    "Only approved staff can perform check-in.");
        }

        if (!"DOCTOR".equals(staff.getRole())
                && !"HOSPITAL_ADMIN".equals(staff.getRole())) {

            throw new RuntimeException(
                    "You are not authorized to perform check-in.");
        }

        Hospital staffHospital = staff.getHospital();

        if (staffHospital == null
                || !"APPROVED".equals(staffHospital.getStatus())) {

            throw new RuntimeException(
                    "Check-in is available only to approved hospital staff.");
        }

        // Lock the appointment to prevent simultaneous duplicate scans.
        Appointment appointment = appointmentRepository
                .findByQrTokenForUpdate(qrToken)
                .orElseThrow(() ->
                        new RuntimeException("Invalid appointment QR code."));

        // Verify hospital ownership.
        Hospital appointmentHospital =
                appointment.getDepartment().getHospital();

        if (appointmentHospital == null
                || !staffHospital.getId().equals(
                appointmentHospital.getId())) {

            throw new RuntimeException(
                    "This appointment does not belong to your hospital.");
        }

        // Only appointments scheduled for today can be checked in.
        if (!LocalDate.now().equals(appointment.getAppointmentDate())) {
            throw new RuntimeException(
                    "Check-in is available only on the appointment date.");
        }

        if (appointment.isCheckedIn()) {
            throw new RuntimeException(
                    "This appointment has already been checked in.");
        }

        if (!"BOOKED".equals(appointment.getStatus())) {
            throw new RuntimeException(
                    "This appointment is not available for check-in.");
        }

        // Find the queue token linked to this appointment.
        QueueToken queueToken = queueTokenRepository
                .findByAppointment(appointment)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Queue token not found for this appointment."));

        if (!"BOOKED".equals(queueToken.getStatus())) {
            throw new RuntimeException(
                    "This queue token is not available for check-in.");
        }

        // Record successful check-in.
        appointment.setCheckedIn(true);
        appointment.setCheckInTime(LocalDateTime.now());

        appointmentRepository.save(appointment);

        // Activate the patient's queue position.
        queueToken.setStatus("WAITING");

        queueTokenRepository.save(queueToken);

        return "Check-in successful! Queue token: "
                + queueToken.getTokenNumber();
    }
}
