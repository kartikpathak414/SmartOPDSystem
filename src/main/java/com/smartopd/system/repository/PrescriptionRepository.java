
package com.smartopd.system.repository;

import com.smartopd.system.model.Prescription;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Doctor;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PrescriptionRepository
        extends JpaRepository<Prescription, Long> {

    // Existing methods

    List<Prescription> findByPatientOrderByPrescribedAtDesc(
            Patient patient
    );

    List<Prescription> findByDoctorOrderByPrescribedAtDesc(
            Doctor doctor
    );

    // Hospital-specific prescription retrieval

    List<Prescription>
    findByPatientIdAndDoctorHospitalIdOrderByPrescribedAtDesc(
            Long patientId,
            Long hospitalId
    );

    List<Prescription>
    findByMedicalRecordIdAndDoctorHospitalIdOrderByPrescribedAtDesc(
            Long medicalRecordId,
            Long hospitalId
    );
}
