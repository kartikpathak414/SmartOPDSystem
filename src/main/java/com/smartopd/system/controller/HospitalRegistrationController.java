
package com.smartopd.system.controller;

import com.smartopd.system.service.HospitalRegistrationService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@Controller
public class HospitalRegistrationController {

    private final HospitalRegistrationService hospitalRegistrationService;

    public HospitalRegistrationController(
            HospitalRegistrationService hospitalRegistrationService) {
        this.hospitalRegistrationService = hospitalRegistrationService;
    }

    @GetMapping("/doctor/register-hospital")
    public String showRegistrationForm(Model model) {
        model.addAttribute("hospitalForm", new HospitalForm());
        return "doctor-register-hospital";
    }

    @PostMapping("/doctor/register-hospital")
    public String registerHospital(
            @Valid @ModelAttribute("hospitalForm") HospitalForm form,
            BindingResult result,
            Model model) {

        if (result.hasErrors()) {
            return "doctor-register-hospital";
        }

        try {
            List<String> departments = Arrays.stream(
                            form.getDepartmentNames().split(","))
                    .map(String::trim)
                    .filter(name -> !name.isBlank())
                    .distinct()
                    .toList();

            hospitalRegistrationService.registerNewHospital(
                    form.getHospitalName(),
                    form.getAddress(),
                    form.getCity(),
                    form.getHospitalPhone(),
                    form.getHospitalEmail(),
                    form.getDoctorName(),
                    form.getDoctorEmail(),
                    form.getDoctorPassword(),
                    departments
            );

            model.addAttribute("successMessage",
                    "Hospital registration submitted successfully! "
                            + "Your account is waiting for approval.");

            return "registration-success";

        } catch (RuntimeException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "doctor-register-hospital";
        }
    }

    public static class HospitalForm {

        @NotBlank
        private String hospitalName;

        @NotBlank
        private String address;

        @NotBlank
        private String city;

        @NotBlank
        private String hospitalPhone;

        @NotBlank
        @Email
        private String hospitalEmail;

        @NotBlank
        private String doctorName;

        @NotBlank
        @Email
        private String doctorEmail;

        @NotBlank
        private String doctorPassword;

        @NotBlank
        private String departmentNames;

        public String getHospitalName() { return hospitalName; }
        public void setHospitalName(String hospitalName) { this.hospitalName = hospitalName; }

        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }

        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }

        public String getHospitalPhone() { return hospitalPhone; }
        public void setHospitalPhone(String hospitalPhone) { this.hospitalPhone = hospitalPhone; }

        public String getHospitalEmail() { return hospitalEmail; }
        public void setHospitalEmail(String hospitalEmail) { this.hospitalEmail = hospitalEmail; }

        public String getDoctorName() { return doctorName; }
        public void setDoctorName(String doctorName) { this.doctorName = doctorName; }

        public String getDoctorEmail() { return doctorEmail; }
        public void setDoctorEmail(String doctorEmail) { this.doctorEmail = doctorEmail; }

        public String getDoctorPassword() { return doctorPassword; }
        public void setDoctorPassword(String doctorPassword) { this.doctorPassword = doctorPassword; }

        public String getDepartmentNames() { return departmentNames; }
        public void setDepartmentNames(String departmentNames) { this.departmentNames = departmentNames; }
    }
}
