package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.service.MedicalRecordService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/patient/medical-records")
public class PatientMedicalRecordController {

    private final MedicalRecordService medicalRecordService;
    private final PatientRepository patientRepository;

    public PatientMedicalRecordController(
            MedicalRecordService medicalRecordService,
            PatientRepository patientRepository) {

        this.medicalRecordService = medicalRecordService;
        this.patientRepository = patientRepository;
    }

    // View logged-in patient's medical records.
    @GetMapping
    public String viewMedicalRecords(
            Authentication authentication,
            Model model) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient account not found."));

        model.addAttribute(
                "medicalRecords",
                medicalRecordService.getPatientRecords(patient)
        );

        model.addAttribute("patient", patient);

        return "patient-medical-records";
    }
}
