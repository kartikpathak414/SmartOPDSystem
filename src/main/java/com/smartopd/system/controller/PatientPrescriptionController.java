
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.service.PrescriptionService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/patient/prescriptions")
public class PatientPrescriptionController {

    private final PrescriptionService prescriptionService;
    private final PatientRepository patientRepository;

    public PatientPrescriptionController(
            PrescriptionService prescriptionService,
            PatientRepository patientRepository) {

        this.prescriptionService = prescriptionService;
        this.patientRepository = patientRepository;
    }

    @GetMapping
    public String viewPrescriptions(
            Authentication authentication,
            Model model) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient account not found."));

        model.addAttribute(
                "prescriptions",
                prescriptionService.getPatientPrescriptions(patient)
        );

        model.addAttribute("patient", patient);

        return "patient-prescriptions";
    }
}
