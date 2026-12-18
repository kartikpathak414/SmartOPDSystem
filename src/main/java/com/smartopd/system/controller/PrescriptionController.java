
package com.smartopd.system.controller;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.MedicalRecord;
import com.smartopd.system.model.Prescription;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.service.MedicalRecordService;
import com.smartopd.system.service.PrescriptionService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/doctor/prescriptions")
public class PrescriptionController {

    private final PrescriptionService prescriptionService;
    private final MedicalRecordService medicalRecordService;
    private final DoctorRepository doctorRepository;

    public PrescriptionController(
            PrescriptionService prescriptionService,
            MedicalRecordService medicalRecordService,
            DoctorRepository doctorRepository) {

        this.prescriptionService = prescriptionService;
        this.medicalRecordService = medicalRecordService;
        this.doctorRepository = doctorRepository;
    }

    // Identify and verify the logged-in doctor.
    private Doctor getApprovedDoctor(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new SecurityException("Please log in first.");
        }

        Doctor doctor = doctorRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new SecurityException("Doctor account not found."));

        if (!"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {

            throw new SecurityException(
                    "Only approved doctors can issue prescriptions."
            );
        }

        if (doctor.getHospital() == null
                || doctor.getDepartment() == null
                || !"APPROVED".equals(doctor.getHospital().getStatus())) {

            throw new SecurityException(
                    "An approved hospital and department assignment are required."
            );
        }

        return doctor;
    }

    // Open prescription form.
    @GetMapping("/new")
    public String showPrescriptionForm(
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getApprovedDoctor(authentication);

            List<MedicalRecord> records =
                    medicalRecordService.getDoctorRecords(doctor);

            model.addAttribute("medicalRecords", records);

            return "prescription-form";

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );

            return "redirect:/doctor/dashboard";
        }
    }

    // Create a prescription.
    @PostMapping("/create")
    public String createPrescription(
            Authentication authentication,

            @RequestParam Long medicalRecordId,
            @RequestParam String medicineName,

            @RequestParam(required = false) String dosage,
            @RequestParam(required = false) String frequency,
            @RequestParam(required = false) String duration,
            @RequestParam(required = false) String instructions,

            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getApprovedDoctor(authentication);

            // Find only records created by this doctor.
            MedicalRecord record = medicalRecordService
                    .getDoctorRecords(doctor)
                    .stream()
                    .filter(r -> r.getId().equals(medicalRecordId))
                    .findFirst()
                    .orElseThrow(() ->
                            new SecurityException(
                                    "Medical record not found or not authorized."
                            ));

            // Patient is derived from the verified medical record.
            Prescription prescription =
                    prescriptionService.createPrescription(
                            doctor,
                            record.getPatient(),
                            medicalRecordId,
                            medicineName,
                            dosage,
                            frequency,
                            duration,
                            instructions
                    );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Prescription created successfully!"
            );

            redirectAttributes.addFlashAttribute(
                    "prescriptionId",
                    prescription.getId()
            );

            return "redirect:/doctor/dashboard";

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to create prescription."
                            : e.getMessage()
            );

            return "redirect:/doctor/prescriptions/new";
        }
    }
}
