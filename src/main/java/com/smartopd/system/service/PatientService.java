
package com.smartopd.system.service;

import com.smartopd.system.model.Patient;
import com.smartopd.system.repository.PatientRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;

    public PatientService(PatientRepository patientRepository,
                          PasswordEncoder passwordEncoder) {
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Patient registerPatient(Patient patient) {

        if (patientRepository.existsByEmail(patient.getEmail())) {
            throw new RuntimeException("Email is already registered!");
        }

        patient.setPassword(
                passwordEncoder.encode(patient.getPassword())
        );

        return patientRepository.save(patient);
    }
}
