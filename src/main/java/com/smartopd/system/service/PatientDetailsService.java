
package com.smartopd.system.service;

import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.PlatformAdmin;
import com.smartopd.system.model.Staff;

import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.PlatformAdminRepository;
import com.smartopd.system.repository.StaffRepository;

import org.springframework.stereotype.Service;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

@Service
public class PatientDetailsService implements UserDetailsService {

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final StaffRepository staffRepository;

    public PatientDetailsService(
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            PlatformAdminRepository platformAdminRepository,
            StaffRepository staffRepository) {

        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.platformAdminRepository = platformAdminRepository;
        this.staffRepository = staffRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        email = email.trim();

        // 1. Super Admin or Platform Admin
        PlatformAdmin platformAdmin =
                platformAdminRepository.findByEmail(email).orElse(null);

        if (platformAdmin != null) {

            String adminRole = platformAdmin.getRole();

            if (!"SUPER_ADMIN".equals(adminRole)
                    && !"PLATFORM_ADMIN".equals(adminRole)) {

                throw new UsernameNotFoundException(
                        "Invalid administrator role");
            }

            return User.withUsername(platformAdmin.getEmail())
                    .password(platformAdmin.getPassword())
                    .roles(adminRole)
                    .disabled(
                            !"APPROVED".equals(platformAdmin.getStatus()))
                    .build();
        }

        // 2. Patient
        Patient patient = patientRepository.findByEmail(email)
                .orElse(null);

        if (patient != null) {

            return User.withUsername(patient.getEmail())
                    .password(patient.getPassword())
                    .roles("PATIENT")
                    .build();
        }

        // 3. Doctor or Hospital Admin
        Doctor doctor = doctorRepository.findByEmail(email)
                .orElse(null);

        if (doctor != null) {

            String role = doctor.getRole();

            if (!"DOCTOR".equals(role)
                    && !"HOSPITAL_ADMIN".equals(role)) {

                throw new UsernameNotFoundException(
                        "Invalid account role");
            }

            Hospital hospital = doctor.getHospital();

            boolean doctorPending =
                    "PENDING".equals(doctor.getStatus());

            boolean doctorApproved =
                    "APPROVED".equals(doctor.getStatus());

            boolean approved;

            if ("HOSPITAL_ADMIN".equals(role)) {

                approved = doctorApproved
                        && hospital != null
                        && "APPROVED".equals(hospital.getStatus());

            } else if (hospital == null) {

                approved = doctorPending || doctorApproved;

            } else {

                approved = "APPROVED".equals(hospital.getStatus())
                        && (doctorPending || doctorApproved);
            }

            return User.withUsername(doctor.getEmail())
                    .password(doctor.getPassword())
                    .roles(role)
                    .disabled(!approved)
                    .build();
        }

        // 4. Hospital Staff / Finance Employees
        List<Staff> staffAccounts =
                staffRepository.findByEmailIgnoreCaseAndLoginEnabledTrue(
                        email
                );

        // Reject duplicate email accounts across hospitals
        if (staffAccounts.size() > 1) {
            throw new UsernameNotFoundException(
                    "Multiple staff accounts use this email. Contact your administrator.");
        }

        if (staffAccounts.size() == 1) {

            Staff staff = staffAccounts.get(0);

            Hospital hospital = staff.getHospital();

            if (hospital == null
                    || !"ACTIVE".equalsIgnoreCase(
                    staff.getEmploymentStatus())
                    || !"APPROVED".equalsIgnoreCase(
                    hospital.getStatus())) {

                throw new UsernameNotFoundException(
                        "Staff account is inactive or hospital is not approved.");
            }

            String staffRole = staff.getStaffRole();

            if (!List.of(
                    "STAFF",
                    "FINANCE_MANAGER",
                    "ACCOUNTANT",
                    "CASHIER",
                    "AUDITOR"
            ).contains(staffRole)) {

                throw new UsernameNotFoundException(
                        "Invalid staff role.");
            }

            if (staff.getPassword() == null
                    || staff.getPassword().isBlank()) {

                throw new UsernameNotFoundException(
                        "Staff login credentials are not configured.");
            }

            return User.withUsername(staff.getEmail())
                    .password(staff.getPassword())
                    .roles(staffRole)
                    .build();
        }

        throw new UsernameNotFoundException("Account not found");
    }
}
