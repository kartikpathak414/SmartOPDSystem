
package com.smartopd.system.service;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Hospital;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.DepartmentRepository;
import com.smartopd.system.repository.HospitalRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final DepartmentRepository departmentRepository;
    private final HospitalRepository hospitalRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            DepartmentRepository departmentRepository,
            HospitalRepository hospitalRepository,
            PasswordEncoder passwordEncoder) {

        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.departmentRepository = departmentRepository;
        this.hospitalRepository = hospitalRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Registration for hospital or independent doctors
    @Transactional
    public Doctor registerDoctor(
            String fullName,
            String email,
            String password,
            Long hospitalId,
            Long departmentId,
            String clinicName,
            String clinicAddress) {

        String cleanEmail = email.trim().toLowerCase();

        checkEmail(cleanEmail);

        Doctor doctor = new Doctor();

        doctor.setFullName(fullName.trim());
        doctor.setEmail(cleanEmail);
        doctor.setPassword(passwordEncoder.encode(password));
        doctor.setRole("DOCTOR");
        doctor.setStatus("PENDING");

        if (hospitalId != null) {

            Hospital hospital = hospitalRepository.findById(hospitalId)
                    .orElseThrow(() ->
                            new RuntimeException("Hospital not found."));

            if (!"APPROVED".equals(hospital.getStatus())) {
                throw new RuntimeException(
                        "This hospital is not approved yet.");
            }

            if (departmentId == null) {
                throw new RuntimeException(
                        "Please select a department.");
            }

            Department department = departmentRepository
                    .findById(departmentId)
                    .orElseThrow(() ->
                            new RuntimeException("Department not found."));

            if (department.getHospital() == null
                    || !hospital.getId().equals(
                    department.getHospital().getId())) {
                throw new RuntimeException(
                        "Department does not belong to this hospital.");
            }

            doctor.setHospital(hospital);
            doctor.setDepartment(department);

        } else {

            if (clinicName == null || clinicName.isBlank()) {
                throw new RuntimeException(
                        "Please enter your clinic name.");
            }

            if (clinicAddress == null || clinicAddress.isBlank()) {
                throw new RuntimeException(
                        "Please enter your clinic address.");
            }

            doctor.setClinicName(clinicName.trim());
            doctor.setClinicAddress(clinicAddress.trim());
        }

        return doctorRepository.save(doctor);
    }

    // Registration by an existing hospital admin
    @Transactional
    public Doctor registerDoctorForHospitalAdmin(
            String fullName,
            String email,
            String password,
            Hospital hospital,
            Long departmentId) {

        if (!"APPROVED".equals(hospital.getStatus())) {
            throw new RuntimeException("Hospital is not approved.");
        }

        String cleanEmail = email.trim().toLowerCase();

        checkEmail(cleanEmail);

        return createHospitalDoctor(
                fullName, cleanEmail, password, hospital, departmentId);
    }

    private Doctor createHospitalDoctor(
            String fullName,
            String email,
            String password,
            Hospital hospital,
            Long departmentId) {

        Department department = departmentRepository
                .findById(departmentId)
                .orElseThrow(() ->
                        new RuntimeException("Department not found."));

        if (department.getHospital() == null
                || !hospital.getId().equals(
                department.getHospital().getId())) {
            throw new RuntimeException(
                    "Department does not belong to your hospital.");
        }

        Doctor doctor = new Doctor();

        doctor.setFullName(fullName.trim());
        doctor.setEmail(email);
        doctor.setPassword(passwordEncoder.encode(password));
        doctor.setHospital(hospital);
        doctor.setDepartment(department);
        doctor.setRole("DOCTOR");
        doctor.setStatus("PENDING");

        return doctorRepository.save(doctor);
    }

    private void checkEmail(String email) {

        if (doctorRepository.existsByEmail(email)
                || patientRepository.existsByEmail(email)) {
            throw new RuntimeException(
                    "This email is already registered!");
        }
    }
}
