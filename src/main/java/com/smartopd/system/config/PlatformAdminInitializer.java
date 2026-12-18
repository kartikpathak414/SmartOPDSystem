
package com.smartopd.system.config;

import com.smartopd.system.model.PlatformAdmin;
import com.smartopd.system.repository.PlatformAdminRepository;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.DoctorRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class PlatformAdminInitializer implements CommandLineRunner {

    private final PlatformAdminRepository platformAdminRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;

    public PlatformAdminInitializer(
            PlatformAdminRepository platformAdminRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            PasswordEncoder passwordEncoder) {

        this.platformAdminRepository = platformAdminRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        String name = System.getenv("APP_PLATFORM_ADMIN_NAME");
        String email = System.getenv("APP_PLATFORM_ADMIN_EMAIL");
        String password = System.getenv("APP_PLATFORM_ADMIN_PASSWORD");

        if (name == null || name.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isBlank()) {

            System.out.println(
                    "Super Admin initialization skipped. Environment variables are missing."
            );
            return;
        }

        email = email.trim().toLowerCase();

        if (password.length() < 12) {
            System.out.println(
                    "Super Admin initialization failed: password must contain at least 12 characters."
            );
            return;
        }

        boolean superAdminExists =
                platformAdminRepository.findAll().stream()
                        .anyMatch(admin ->
                                "SUPER_ADMIN".equals(admin.getRole()));

        PlatformAdmin existingAdmin =
                platformAdminRepository.findByEmail(email).orElse(null);

        if (existingAdmin != null) {

            if ("SUPER_ADMIN".equals(existingAdmin.getRole())) {
                System.out.println("Super Admin account already exists.");
                return;
            }

            if (superAdminExists) {
                System.out.println(
                        "Super Admin already exists. No additional Super Admin was created."
                );
                return;
            }

            existingAdmin.setRole("SUPER_ADMIN");
            existingAdmin.setStatus("APPROVED");

            platformAdminRepository.save(existingAdmin);

            System.out.println(
                    "Existing Platform Admin promoted to Super Admin."
            );
            return;
        }

        if (superAdminExists) {
            System.out.println(
                    "Super Admin already exists. Initialization skipped."
            );
            return;
        }

        if (patientRepository.existsByEmail(email)
                || doctorRepository.existsByEmail(email)) {

            System.out.println(
                    "Super Admin initialization failed: email is already registered."
            );
            return;
        }

        PlatformAdmin superAdmin = new PlatformAdmin();

        superAdmin.setFullName(name.trim());
        superAdmin.setEmail(email);
        superAdmin.setPassword(passwordEncoder.encode(password));
        superAdmin.setRole("SUPER_ADMIN");
        superAdmin.setStatus("APPROVED");

        platformAdminRepository.save(superAdmin);

        System.out.println("First Super Admin created successfully.");
    }
}
