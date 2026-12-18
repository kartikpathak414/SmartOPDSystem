
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.QueueToken;

import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.QueueTokenRepository;

import com.smartopd.system.service.AppointmentService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class MyAppointmentsController {

    private final AppointmentService appointmentService;
    private final PatientRepository patientRepository;
    private final QueueTokenRepository queueTokenRepository;

    public MyAppointmentsController(
            AppointmentService appointmentService,
            PatientRepository patientRepository,
            QueueTokenRepository queueTokenRepository) {

        this.appointmentService = appointmentService;
        this.patientRepository = patientRepository;
        this.queueTokenRepository = queueTokenRepository;
    }

    @GetMapping("/my-appointments")
    public String myAppointments(
            Authentication authentication,
            Model model) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient not found"));

        List<Appointment> appointments =
                appointmentService.getPatientAppointments(patient);

        Map<Long, QueueToken> queueTokens = new HashMap<>();

        for (Appointment appointment : appointments) {

            queueTokenRepository.findByAppointment(appointment)
                    .ifPresent(token ->
                            queueTokens.put(appointment.getId(), token)
                    );
        }

        LocalDateTime currentTime = LocalDateTime.now();
        LocalDate today = LocalDate.now();

        // Find appointments for which the patient should leave now.
        List<Appointment> leaveHomeAlerts = appointments.stream()
                .filter(appointment ->
                        appointment.getAppointmentDate() != null
                )
                .filter(appointment ->
                        appointment.getAppointmentDate().equals(today)
                )
                .filter(appointment ->
                        appointment.getSuggestedDepartureTime() != null
                )
                .filter(appointment ->
                        !appointment.isCheckedIn()
                )
                .filter(appointment ->
                        !appointment.isLeaveHomeAlertSent()
                )
                .filter(appointment ->
                        !appointment.getSuggestedDepartureTime()
                                .isAfter(currentTime)
                )
                .collect(Collectors.toList());

        model.addAttribute("appointments", appointments);
        model.addAttribute("queueTokens", queueTokens);
        model.addAttribute("leaveHomeAlerts", leaveHomeAlerts);

        return "my-appointments";
    }
}
