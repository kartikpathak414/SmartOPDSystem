
package com.smartopd.system.controller;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.service.DepartmentService;
import com.smartopd.system.repository.DoctorRepository;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/hospital-admin/departments")
public class HospitalDepartmentController {

    private final DepartmentService departmentService;
    private final DoctorRepository doctorRepository;

    public HospitalDepartmentController(
            DepartmentService departmentService,
            DoctorRepository doctorRepository) {

        this.departmentService = departmentService;
        this.doctorRepository = doctorRepository;
    }

    @PostMapping("/add")
    public String addDepartment(
            @RequestParam String name,
            @RequestParam(required = false) String description,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        try {
            Doctor admin = doctorRepository.findByEmail(principal.getName())
                    .orElseThrow(() ->
                            new RuntimeException("Admin account not found."));

            if (!"HOSPITAL_ADMIN".equals(admin.getRole())
                    || !"APPROVED".equals(admin.getStatus())
                    || !"APPROVED".equals(admin.getHospital().getStatus())) {
                throw new RuntimeException(
                        "Your hospital admin account is not approved.");
            }

            departmentService.addDepartment(
                    name,
                    description,
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Department added successfully!"
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }
}
