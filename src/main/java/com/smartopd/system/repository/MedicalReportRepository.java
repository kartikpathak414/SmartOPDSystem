
package com.smartopd.system.repository;

import com.smartopd.system.model.MedicalReport;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MedicalReportRepository
        extends JpaRepository<MedicalReport, Long> {

    // Find all reports of a patient belonging to a hospital
    List<MedicalReport>
    findByPatientIdAndDoctorHospitalIdOrderByUploadedAtDesc(
            Long patientId,
            Long hospitalId
    );

    // Find reports linked to a medical record within a hospital
    List<MedicalReport>
    findByMedicalRecordIdAndDoctorHospitalIdOrderByUploadedAtDesc(
            Long medicalRecordId,
            Long hospitalId
    );

    // Securely find a report belonging to a specific hospital
    Optional<MedicalReport> findByIdAndDoctorHospitalId(
            Long reportId,
            Long hospitalId
    );
}
