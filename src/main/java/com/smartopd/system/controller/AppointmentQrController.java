
package com.smartopd.system.controller;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.service.QrCodeService;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class AppointmentQrController {

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final QrCodeService qrCodeService;

    public AppointmentQrController(
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            QrCodeService qrCodeService) {

        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/patient/appointments/{id}/qr")
    public ResponseEntity<byte[]> getAppointmentQr(
            @PathVariable Long id,
            Authentication authentication) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient not found")
                );

        Appointment appointment = appointmentRepository
                .findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Appointment not found")
                );

        // Verify that the logged-in patient owns this appointment.
        if (!appointment.getPatient().getId().equals(patient.getId())) {
            return ResponseEntity.status(403).build();
        }

        byte[] qrImage = qrCodeService.generateQrCode(
                appointment.getQrToken()
        );

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store, no-cache, must-revalidate"
                )
                .contentType(MediaType.IMAGE_PNG)
                .body(qrImage);
    }
}
