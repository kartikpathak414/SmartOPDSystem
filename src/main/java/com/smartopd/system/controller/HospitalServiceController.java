package com.smartopd.system.controller;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.HospitalService;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.HospitalServiceRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/hospital-admin/services")
public class HospitalServiceController {

    private final DoctorRepository doctorRepository;
    private final HospitalServiceRepository hospitalServiceRepository;

    public HospitalServiceController(
            DoctorRepository doctorRepository,
            HospitalServiceRepository hospitalServiceRepository) {
        this.doctorRepository = doctorRepository;
        this.hospitalServiceRepository = hospitalServiceRepository;
    }

    private Doctor getApprovedAdmin(Principal principal) {

        if (principal == null) {
            throw new SecurityException("Authentication required.");
        }

        Doctor admin = doctorRepository.findByEmail(principal.getName())
                .orElseThrow(() ->
                        new SecurityException("Hospital Admin not found."));

        if (!"HOSPITAL_ADMIN".equals(admin.getRole())
                || !"APPROVED".equals(admin.getStatus())
                || admin.getHospital() == null
                || !"APPROVED".equals(admin.getHospital().getStatus())) {

            throw new SecurityException(
                    "You are not authorized to manage hospital services.");
        }

        return admin;
    }

    // Display hospital services and their fees
    @GetMapping
    public String servicesPage(Principal principal, Model model) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();

        List<HospitalService> services =
                hospitalServiceRepository
                        .findByHospitalId(hospital.getId());

        model.addAttribute("admin", admin);
        model.addAttribute("hospital", hospital);
        model.addAttribute("services", services);

        return "hospital-admin-services";
    }

    // Add a new hospital service and fee
    @PostMapping("/add")
    public String addService(
            @RequestParam String serviceName,
            @RequestParam String category,
            @RequestParam(required = false) String description,
            @RequestParam BigDecimal fee,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();

        try {

            String cleanName = serviceName.trim();
            String cleanCategory =
                    category.trim().toUpperCase(Locale.ROOT);

            if (cleanName.isBlank() || cleanCategory.isBlank()) {
                throw new IllegalArgumentException(
                        "Service name and category are required.");
            }

            if (fee == null || fee.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(
                        "Fee cannot be negative.");
            }

            if (!List.of(
                    "REGISTRATION",
                    "CONSULTATION",
                    "TEST",
                    "REPORT",
                    "SCAN",
                    "PROCEDURE",
                    "OTHER"
            ).contains(cleanCategory)) {
                throw new IllegalArgumentException(
                        "Invalid service category.");
            }

            if (hospitalServiceRepository
                    .existsByHospitalIdAndServiceNameIgnoreCase(
                            hospital.getId(), cleanName)) {
                throw new IllegalArgumentException(
                        "This service already exists in your hospital.");
            }

            HospitalService service = new HospitalService();

            service.setHospital(hospital);
            service.setServiceName(cleanName);
            service.setCategory(cleanCategory);
            service.setDescription(description);
            service.setFee(fee);
            service.setActive(true);

            hospitalServiceRepository.save(service);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Hospital service and fee added successfully.");

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/hospital-admin/services";
    }

    // Update an existing service fee
    @PostMapping("/{serviceId}/update")
    public String updateService(
            @PathVariable Long serviceId,
            @RequestParam String serviceName,
            @RequestParam String category,
            @RequestParam(required = false) String description,
            @RequestParam BigDecimal fee,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();

        try {

            HospitalService service = hospitalServiceRepository
                    .findByIdAndHospitalId(serviceId, hospital.getId())
                    .orElseThrow(() ->
                            new SecurityException(
                                    "Service not found in your hospital."));

            String cleanName = serviceName.trim();
            String cleanCategory =
                    category.trim().toUpperCase(Locale.ROOT);

            if (cleanName.isBlank() || cleanCategory.isBlank()) {
                throw new IllegalArgumentException(
                        "Service name and category are required.");
            }

            if (fee == null || fee.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(
                        "Fee cannot be negative.");
            }

            if (!List.of(
                    "REGISTRATION",
                    "CONSULTATION",
                    "TEST",
                    "REPORT",
                    "SCAN",
                    "PROCEDURE",
                    "OTHER"
            ).contains(cleanCategory)) {
                throw new IllegalArgumentException(
                        "Invalid service category.");
            }

            boolean duplicate =
                    hospitalServiceRepository
                            .existsByHospitalIdAndServiceNameIgnoreCase(
                                    hospital.getId(), cleanName);

            if (duplicate && !service.getServiceName()
                    .equalsIgnoreCase(cleanName)) {
                throw new IllegalArgumentException(
                        "Another service already uses this name.");
            }

            service.setServiceName(cleanName);
            service.setCategory(cleanCategory);
            service.setDescription(description);
            service.setFee(fee);

            hospitalServiceRepository.save(service);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Hospital service updated successfully.");

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/hospital-admin/services";
    }

    // Activate or deactivate a service
    @PostMapping("/{serviceId}/status")
    public String updateServiceStatus(
            @PathVariable Long serviceId,
            @RequestParam boolean active,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();

        try {

            HospitalService service = hospitalServiceRepository
                    .findByIdAndHospitalId(serviceId, hospital.getId())
                    .orElseThrow(() ->
                            new SecurityException(
                                    "Service not found in your hospital."));

            service.setActive(active);
            hospitalServiceRepository.save(service);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    active
                            ? "Service activated successfully."
                            : "Service deactivated successfully.");

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/hospital-admin/services";
    }
}
