
package com.smartopd.system.controller;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.PlatformAdmin;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.PlatformAdminRepository;
import com.smartopd.system.repository.PatientRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;

import java.util.List;

@Controller
public class PlatformAdminController {

    private final DoctorRepository doctorRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;

    public PlatformAdminController(
            DoctorRepository doctorRepository,
            PlatformAdminRepository platformAdminRepository,
            PatientRepository patientRepository,
            PasswordEncoder passwordEncoder) {

        this.doctorRepository = doctorRepository;
        this.platformAdminRepository = platformAdminRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // PLATFORM ADMIN DASHBOARD
    @GetMapping("/platform-admin/dashboard")
    public String dashboard(
            Authentication authentication,
            Model model) {

        PlatformAdmin admin = getPlatformAdmin(authentication);

        List<Doctor> pendingDoctors =
                doctorRepository.findAll().stream()
                        .filter(doctor ->
                                "DOCTOR".equals(doctor.getRole())
                                        && doctor.getHospital() == null
                                        && "PENDING".equals(doctor.getStatus()))
                        .toList();

        model.addAttribute("admin", admin);
        model.addAttribute("pendingDoctors", pendingDoctors);

        return "platform-admin-dashboard";
    }

    // SUPER ADMIN - MANAGE PLATFORM ADMINS
    @GetMapping("/platform-admin/admins")
    public String manageAdmins(
            Authentication authentication,
            Model model) {

        requireSuperAdmin(authentication);

        model.addAttribute(
                "admins",
                platformAdminRepository.findAll());

        return "super-admin-manage-admins";
    }

    // SUPER ADMIN - CREATE PLATFORM ADMIN
    @PostMapping("/platform-admin/admins/create")
    public String createAdmin(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String password,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        requireSuperAdmin(authentication);

        String cleanEmail = email.trim().toLowerCase();

        if (fullName.isBlank()
                || cleanEmail.isBlank()
                || password.length() < 12) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Enter valid details and a password of at least 12 characters.");

            return "redirect:/platform-admin/admins";
        }

        if (platformAdminRepository.existsByEmail(cleanEmail)
                || patientRepository.existsByEmail(cleanEmail)
                || doctorRepository.existsByEmail(cleanEmail)) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This email is already registered.");

            return "redirect:/platform-admin/admins";
        }

        PlatformAdmin admin = new PlatformAdmin();

        admin.setFullName(fullName.trim());
        admin.setEmail(cleanEmail);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole("PLATFORM_ADMIN");
        admin.setStatus("APPROVED");

        platformAdminRepository.save(admin);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Platform Admin created successfully.");

        return "redirect:/platform-admin/admins";
    }

    // APPROVE INDEPENDENT DOCTOR
    @PostMapping("/platform-admin/doctors/{doctorId}/approve")
    public String approveDoctor(
            @PathVariable Long doctorId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        getPlatformAdmin(authentication);

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Doctor not found."));

        if (!"DOCTOR".equals(doctor.getRole())
                || doctor.getHospital() != null
                || !"PENDING".equals(doctor.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This doctor cannot be approved through this action.");

            return "redirect:/platform-admin/dashboard";
        }

        doctor.setStatus("APPROVED");
        doctorRepository.save(doctor);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Independent doctor approved successfully.");

        return "redirect:/platform-admin/dashboard";
    }

    // REJECT INDEPENDENT DOCTOR
    @PostMapping("/platform-admin/doctors/{doctorId}/reject")
    public String rejectDoctor(
            @PathVariable Long doctorId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        getPlatformAdmin(authentication);

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Doctor not found."));

        if (!"DOCTOR".equals(doctor.getRole())
                || doctor.getHospital() != null
                || !"PENDING".equals(doctor.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This doctor cannot be rejected through this action.");

            return "redirect:/platform-admin/dashboard";
        }

        doctor.setStatus("REJECTED");
        doctorRepository.save(doctor);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Independent doctor registration rejected.");

        return "redirect:/platform-admin/dashboard";
    }

    // CHECK PLATFORM ADMIN LOGIN
    private PlatformAdmin getPlatformAdmin(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new IllegalStateException(
                    "Please log in first.");
        }

        PlatformAdmin admin = platformAdminRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Platform Admin account not found."));

        if (!"APPROVED".equals(admin.getStatus())
                || (!"SUPER_ADMIN".equals(admin.getRole())
                && !"PLATFORM_ADMIN".equals(admin.getRole()))) {

            throw new IllegalStateException(
                    "You are not authorized to access this page.");
        }

        return admin;
    }

    // CHECK SUPER ADMIN PERMISSION
    private PlatformAdmin requireSuperAdmin(
            Authentication authentication) {

        PlatformAdmin admin = getPlatformAdmin(authentication);

        if (!"SUPER_ADMIN".equals(admin.getRole())) {
            throw new IllegalStateException(
                    "Only the Super Admin can manage Platform Admins.");
        }

        return admin;
    }
}
