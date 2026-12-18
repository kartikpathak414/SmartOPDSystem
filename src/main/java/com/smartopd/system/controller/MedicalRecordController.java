
package com.smartopd.system.controller;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.service.MedicalRecordService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/doctor/medical-records")
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;

    public MedicalRecordController(
            MedicalRecordService medicalRecordService,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            AppointmentRepository appointmentRepository) {

        this.medicalRecordService = medicalRecordService;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
    }

    // Open medical record form.
    @GetMapping("/new")
    public String showMedicalRecordForm() {
        return "medical-record-form";
    }

    // Create a medical record.
    @PostMapping("/create")
    public String createMedicalRecord(
            Authentication authentication,

            @RequestParam Long appointmentId,
            @RequestParam String symptoms,
            @RequestParam String diagnosis,

            @RequestParam(required = false) String clinicalNotes,
            @RequestParam(required = false) String allergies,
            @RequestParam(required = false) String medicalHistory,

            RedirectAttributes redirectAttributes) {

        try {

            if (authentication == null
                    || !authentication.isAuthenticated()) {

                throw new SecurityException(
                        "Please log in as a doctor."
                );
            }

            // Identify the logged-in doctor.
            Doctor doctor = doctorRepository
                    .findByEmail(authentication.getName())
                    .orElseThrow(() ->
                            new SecurityException(
                                    "Doctor account not found."
                            ));

            // Identify the appointment.
            Appointment appointment = appointmentRepository
                    .findById(appointmentId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Appointment not found."
                            ));

            // Patient is derived from the appointment.
            // Patient ID is never accepted from the form.
            Patient patient = appointment.getPatient();

            if (patient == null) {
                throw new IllegalStateException(
                        "Appointment has no registered patient."
                );
            }

            medicalRecordService.createMedicalRecord(
                    doctor,
                    patient,
                    appointment,
                    symptoms,
                    diagnosis,
                    clinicalNotes,
                    allergies,
                    medicalHistory
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Medical record created successfully!"
            );

            return "redirect:/doctor/dashboard";

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to create medical record."
                            : e.getMessage()
            );

            return "redirect:/doctor/medical-records/new";
        }
    }
}
