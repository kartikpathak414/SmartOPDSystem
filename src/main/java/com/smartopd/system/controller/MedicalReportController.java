
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.service.MedicalReportService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class MedicalReportController {

    private final MedicalReportService medicalReportService;
    private final PatientRepository patientRepository;

    public MedicalReportController(
            MedicalReportService medicalReportService,
            PatientRepository patientRepository) {

        this.medicalReportService = medicalReportService;
        this.patientRepository = patientRepository;
    }

    @GetMapping("/patient/medical-reports")
    public String showMedicalReports(
            Authentication authentication,
            Model model) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElse(null);

        if (patient == null) {
            return "redirect:/login";
        }

        return "medical-report";
    }

    @PostMapping("/patient/medical-reports/summarize")
    public String summarizeMedicalReport(
            @RequestParam("file") MultipartFile file,
            Authentication authentication,
            Model model) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElse(null);

        if (patient == null) {
            return "redirect:/login";
        }

        try {
            String summary =
                    medicalReportService.summarizeReport(file);

            model.addAttribute("summary", summary);
            model.addAttribute(
                    "successMessage",
                    "Your medical report has been summarized."
            );

        } catch (IllegalArgumentException e) {

            model.addAttribute("errorMessage", e.getMessage());

        } catch (Exception e) {

            model.addAttribute(
                    "errorMessage",
                    "Unable to summarize the report. Please try again."
            );
        }

        return "medical-report";
    }
}
