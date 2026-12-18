
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.PatientRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ProfileController {

    private final PatientRepository patientRepository;

    public ProfileController(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient not found"));

        model.addAttribute("patient", patient);

        return "profile";
    }
}
