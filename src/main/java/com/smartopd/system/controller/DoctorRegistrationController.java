
package com.smartopd.system.controller;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.repository.HospitalRepository;
import com.smartopd.system.repository.DepartmentRepository;
import com.smartopd.system.service.DoctorService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DoctorRegistrationController {

    private final DoctorService doctorService;
    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;

    public DoctorRegistrationController(
            DoctorService doctorService,
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository) {

        this.doctorService = doctorService;
        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
    }

    // Show doctor registration page
    @GetMapping("/doctor/register")
    public String showRegistrationPage(Model model) {

        model.addAttribute(
                "hospitals",
                hospitalRepository.findAll().stream()
                        .filter(hospital ->
                                "APPROVED".equals(hospital.getStatus()))
                        .toList()
        );

        return "doctor-register";
    }

    // Load departments for selected hospital
    @GetMapping("/doctor/register/departments/{hospitalId}")
    @ResponseBody
    public java.util.List<java.util.Map<String, Object>> getDepartments(
            @PathVariable Long hospitalId) {

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .filter(h -> "APPROVED".equals(h.getStatus()))
                .orElseThrow(() ->
                        new RuntimeException(
                                "Hospital not found or not approved."));

        return departmentRepository.findByHospital(hospital)
                .stream()
                .map(department -> {
                    java.util.Map<String, Object> data =
                            new java.util.HashMap<>();

                    data.put("id", department.getId());
                    data.put("name", department.getName());

                    return data;
                })
                .toList();
    }

    // Register hospital doctor or independent doctor
    @PostMapping("/doctor/register")
    public String registerDoctor(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam(required = false) Long hospitalId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String clinicName,
            @RequestParam(required = false) String clinicAddress,
            RedirectAttributes redirectAttributes,
            Model model) {

        try {

            doctorService.registerDoctor(
                    fullName,
                    email,
                    password,
                    hospitalId,
                    departmentId,
                    clinicName,
                    clinicAddress
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Doctor registration submitted successfully! "
                            + "Your account is pending approval."
            );

            return "redirect:/doctor/register";

        } catch (RuntimeException e) {

            model.addAttribute("errorMessage", e.getMessage());

            model.addAttribute(
                    "hospitals",
                    hospitalRepository.findAll().stream()
                            .filter(hospital ->
                                    "APPROVED".equals(hospital.getStatus()))
                            .toList()
            );

            return "doctor-register";
        }
    }
}
