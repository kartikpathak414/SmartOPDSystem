
package com.smartopd.system.service;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Doctor;

import com.smartopd.system.repository.HospitalRepository;
import com.smartopd.system.repository.DepartmentRepository;
import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.PatientRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class HospitalRegistrationService {

    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;

    public HospitalRegistrationService(
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            PasswordEncoder passwordEncoder) {

        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Doctor registerNewHospital(
            String hospitalName,
            String address,
            String city,
            String hospitalPhone,
            String hospitalEmail,
            String doctorName,
            String doctorEmail,
            String doctorPassword,
            List<String> departmentNames) {

        if (doctorRepository.existsByEmail(doctorEmail)
                || patientRepository.existsByEmail(doctorEmail)) {
            throw new RuntimeException(
                    "Doctor email is already registered.");
        }

        if (hospitalRepository.existsByNameAndCity(hospitalName, city)) {
            throw new RuntimeException(
                    "This hospital may already be registered.");
        }

        if (hospitalRepository.existsByEmail(hospitalEmail)) {
            throw new RuntimeException(
                    "Hospital email is already registered.");
        }

        if (departmentNames == null || departmentNames.isEmpty()) {
            throw new RuntimeException(
                    "Please add at least one department.");
        }

        Hospital hospital = new Hospital();
        hospital.setName(hospitalName.trim());
        hospital.setAddress(address.trim());
        hospital.setCity(city.trim());
        hospital.setPhone(hospitalPhone.trim());
        hospital.setEmail(hospitalEmail.trim());
        hospital.setStatus("PENDING");

        hospital = hospitalRepository.save(hospital);

        Department firstDepartment = null;

        for (String departmentName : departmentNames) {

            if (departmentName == null || departmentName.isBlank()) {
                continue;
            }

            String cleanName = departmentName.trim();

            if (departmentRepository.existsByHospitalAndName(
                    hospital, cleanName)) {
                continue;
            }

            Department department = new Department();
            department.setName(cleanName);
            department.setDescription(cleanName + " department");
            department.setHospital(hospital);

            department = departmentRepository.save(department);

            if (firstDepartment == null) {
                firstDepartment = department;
            }
        }

        if (firstDepartment == null) {
            throw new RuntimeException(
                    "Please enter at least one valid department.");
        }

        Doctor doctor = new Doctor();
        doctor.setFullName(doctorName.trim());
        doctor.setEmail(doctorEmail.trim());
        doctor.setPassword(passwordEncoder.encode(doctorPassword));
        doctor.setHospital(hospital);
        doctor.setDepartment(firstDepartment);
        doctor.setRole("HOSPITAL_ADMIN");
        doctor.setStatus("PENDING");

        return doctorRepository.save(doctor);
    }
}
