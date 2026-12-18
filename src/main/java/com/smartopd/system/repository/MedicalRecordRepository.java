
package com.smartopd.system.repository;

import com.smartopd.system.model.MedicalRecord;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MedicalRecordRepository
        extends JpaRepository<MedicalRecord, Long> {

    // All medical records belonging to a patient

    List<MedicalRecord> findByPatientOrderByConsultationDateDesc(
            Patient patient
    );

    // Records created by a particular doctor

    List<MedicalRecord> findByDoctorOrderByConsultationDateDesc(
            Doctor doctor
    );

    Optional<MedicalRecord> findByIdAndPatient(
            Long id,
            Patient patient
    );

    // Multiple medical records can belong to one appointment

    List<MedicalRecord> findByAppointmentOrderByConsultationDateDesc(
            Appointment appointment
    );

    // Hospital-specific medical records

    List<MedicalRecord>
    findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
            Long patientId,
            Long hospitalId
    );

    List<MedicalRecord>
    findByDoctorHospitalIdOrderByConsultationDateDesc(
            Long hospitalId
    );

    Optional<MedicalRecord>
    findByIdAndPatientIdAndDoctorHospitalId(
            Long recordId,
            Long patientId,
            Long hospitalId
    );

    // Records created by a particular doctor for a particular patient

    List<MedicalRecord>
    findByPatientIdAndDoctorIdOrderByConsultationDateDesc(
            Long patientId,
            Long doctorId
    );
}
