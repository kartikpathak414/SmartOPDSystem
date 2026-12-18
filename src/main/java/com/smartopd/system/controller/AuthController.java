
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.service.PatientService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.security.core.Authentication;

@Controller
public class AuthController {

    private final PatientService patientService;

    public AuthController(PatientService patientService) {
        this.patientService = patientService;
    }

    // Registration page
    @GetMapping("/register")
    public String register(Model model) {
        model.addAttribute("patient", new Patient());
        return "register";
    }

    // Register patient
    @PostMapping("/register")
    public String registerPatient(
            @Valid @ModelAttribute("patient") Patient patient,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            return "register";
        }

        try {
            patientService.registerPatient(patient);
            return "redirect:/register?success";
        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    // Login page
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    // Patient Dashboard
    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {

        model.addAttribute("patientName", authentication.getName());

        return "dashboard";
    }
}
