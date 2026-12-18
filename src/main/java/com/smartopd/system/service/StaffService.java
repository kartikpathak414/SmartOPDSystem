
package com.smartopd.system.service;

import com.smartopd.system.model.Staff;
import com.smartopd.system.model.Hospital;

import com.smartopd.system.repository.StaffRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class StaffService {

    private final StaffRepository staffRepository;
    private final PasswordEncoder passwordEncoder;

    private static final Set<String> ALLOWED_STAFF_ROLES = Set.of(
            "STAFF",
            "FINANCE_MANAGER",
            "ACCOUNTANT",
            "CASHIER",
            "AUDITOR"
    );

    public StaffService(
            StaffRepository staffRepository,
            PasswordEncoder passwordEncoder) {

        this.staffRepository = staffRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Add a new staff member without enabling login
    @Transactional
    public Staff addStaff(
            String fullName,
            String email,
            String phone,
            String designation,
            String departmentName,
            String gender,
            LocalDate joiningDate,
            Hospital hospital) {

        validateHospital(hospital);

        if (fullName == null || fullName.isBlank()) {
            throw new RuntimeException("Staff name is required.");
        }

        if (email == null || email.isBlank()) {
            throw new RuntimeException("Staff email is required.");
        }

        if (designation == null || designation.isBlank()) {
            throw new RuntimeException("Staff designation is required.");
        }

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        boolean emailExists = staffRepository
                .findByHospital(hospital)
                .stream()
                .anyMatch(staff ->
                        staff.getEmail() != null
                                && staff.getEmail().equalsIgnoreCase(cleanEmail));

        if (emailExists) {
            throw new RuntimeException(
                    "A staff member with this email already exists.");
        }

        Staff staff = new Staff();

        staff.setFullName(fullName.trim());
        staff.setEmail(cleanEmail);
        staff.setPhone(phone);
        staff.setDesignation(designation.trim());
        staff.setDepartmentName(departmentName);
        staff.setGender(gender);
        staff.setJoiningDate(joiningDate);
        staff.setEmploymentStatus("ACTIVE");
        staff.setHospital(hospital);

        // New employees cannot log in until an admin configures access.
        staff.setStaffRole("STAFF");
        staff.setLoginEnabled(false);
        staff.setPassword(null);

        return staffRepository.save(staff);
    }

    // Configure or activate a staff login account
    @Transactional
    public Staff configureStaffLogin(
            Long staffId,
            String role,
            String rawPassword,
            Hospital hospital) {

        validateHospital(hospital);

        Staff staff = getStaffById(staffId, hospital);

        if (!"ACTIVE".equalsIgnoreCase(staff.getEmploymentStatus())) {
            throw new RuntimeException(
                    "Only active employees can receive login access.");
        }

        if (!"APPROVED".equalsIgnoreCase(hospital.getStatus())) {
            throw new RuntimeException(
                    "Only approved hospitals can enable staff logins.");
        }

        if (role == null || role.isBlank()) {
            throw new RuntimeException("Staff role is required.");
        }

        String cleanRole = role.trim().toUpperCase(Locale.ROOT);

        if (!ALLOWED_STAFF_ROLES.contains(cleanRole)) {
            throw new RuntimeException("Invalid staff role.");
        }

        if (rawPassword == null || rawPassword.length() < 8) {
            throw new RuntimeException(
                    "Password must contain at least 8 characters.");
        }

        String cleanEmail = staff.getEmail().trim();

        List<Staff> matchingAccounts =
                staffRepository.findByEmailIgnoreCaseAndLoginEnabledTrue(
                        cleanEmail
                );

        boolean anotherAccountExists = matchingAccounts.stream()
                .anyMatch(existing ->
                        !existing.getId().equals(staff.getId()));

        if (anotherAccountExists) {
            throw new RuntimeException(
                    "Another enabled staff account already uses this email.");
        }

        staff.setStaffRole(cleanRole);

        // Always store a BCrypt hash, never the raw password.
        staff.setPassword(passwordEncoder.encode(rawPassword));

        staff.setLoginEnabled(true);

        return staffRepository.save(staff);
    }

    // Get all staff members of a hospital
    @Transactional(readOnly = true)
    public List<Staff> getHospitalStaff(Hospital hospital) {

        validateHospital(hospital);

        return staffRepository.findByHospital(hospital);
    }

    // Get staff by employment status
    @Transactional(readOnly = true)
    public List<Staff> getStaffByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return staffRepository.findByHospitalAndEmploymentStatus(
                hospital, status);
    }

    // Get staff member by ID
    @Transactional(readOnly = true)
    public Staff getStaffById(
            Long staffId,
            Hospital hospital) {

        validateHospital(hospital);

        return staffRepository.findByIdAndHospital(
                        staffId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Staff member not found."));
    }

    // Update staff information
    @Transactional
    public Staff updateStaff(
            Long staffId,
            String fullName,
            String phone,
            String designation,
            String departmentName,
            String gender,
            LocalDate joiningDate,
            Hospital hospital) {

        Staff staff = getStaffById(staffId, hospital);

        if (fullName == null || fullName.isBlank()) {
            throw new RuntimeException("Staff name is required.");
        }

        if (designation == null || designation.isBlank()) {
            throw new RuntimeException("Staff designation is required.");
        }

        staff.setFullName(fullName.trim());
        staff.setPhone(phone);
        staff.setDesignation(designation.trim());
        staff.setDepartmentName(departmentName);
        staff.setGender(gender);
        staff.setJoiningDate(joiningDate);

        return staffRepository.save(staff);
    }

    // Change staff employment status
    @Transactional
    public Staff updateEmploymentStatus(
            Long staffId,
            String status,
            Hospital hospital) {

        validateHospital(hospital);

        if (status == null || !List.of(
                "ACTIVE", "INACTIVE", "ON_LEAVE"
        ).contains(status.toUpperCase(Locale.ROOT))) {

            throw new RuntimeException(
                    "Invalid staff employment status.");
        }

        String cleanStatus = status.toUpperCase(Locale.ROOT);

        Staff staff = getStaffById(staffId, hospital);

        staff.setEmploymentStatus(cleanStatus);

        // Disable login whenever employment is not active.
        if (!"ACTIVE".equals(cleanStatus)) {
            staff.setLoginEnabled(false);
        }

        return staffRepository.save(staff);
    }

    // Count all staff members
    @Transactional(readOnly = true)
    public long countTotalStaff(Hospital hospital) {

        validateHospital(hospital);

        return staffRepository.countByHospital(hospital);
    }

    // Count staff by employment status
    @Transactional(readOnly = true)
    public long countStaffByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return staffRepository.countByHospitalAndEmploymentStatus(
                hospital, status);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
