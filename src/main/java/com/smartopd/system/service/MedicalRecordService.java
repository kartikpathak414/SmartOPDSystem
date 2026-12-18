
package com.smartopd.system.service;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.MedicalRecordRepository;
import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.QueueTokenRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final QueueTokenRepository queueTokenRepository;

    public MedicalRecordService(
            MedicalRecordRepository medicalRecordRepository,
            AppointmentRepository appointmentRepository,
            QueueTokenRepository queueTokenRepository) {

        this.medicalRecordRepository = medicalRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.queueTokenRepository = queueTokenRepository;
    }

    @Transactional
    public MedicalRecord createMedicalRecord(
            Doctor doctor,
            Patient patient,
            Appointment appointment,
            String symptoms,
            String diagnosis,
            String clinicalNotes,
            String allergies,
            String medicalHistory) {

        if (doctor == null || patient == null || appointment == null
                || doctor.getId() == null
                || patient.getId() == null
                || appointment.getId() == null) {

            throw new IllegalArgumentException(
                    "Doctor, patient and appointment are required."
            );
        }

        // Only approved doctors can create medical records.
        if (!"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {

            throw new SecurityException(
                    "Only approved doctors can create medical records."
            );
        }

        // Verify doctor's hospital and department.
        if (doctor.getHospital() == null
                || doctor.getHospital().getId() == null
                || doctor.getDepartment() == null
                || !"APPROVED".equals(doctor.getHospital().getStatus())) {

            throw new SecurityException(
                    "An approved hospital and department assignment are required."
            );
        }

        // Validate required medical information.
        if (symptoms == null || symptoms.isBlank()
                || diagnosis == null || diagnosis.isBlank()) {

            throw new IllegalArgumentException(
                    "Symptoms and diagnosis are required."
            );
        }

        // Retrieve the actual appointment from the database.
        Appointment verifiedAppointment = appointmentRepository
                .findById(appointment.getId())
                .orElseThrow(() ->
                        new SecurityException(
                                "Appointment not found."
                        ));

        // Verify patient ownership.
        if (verifiedAppointment.getPatient() == null
                || !verifiedAppointment.getPatient().getId()
                .equals(patient.getId())) {

            throw new SecurityException(
                    "Appointment does not belong to this patient."
            );
        }

        // Patient must check in before consultation.
        if (!verifiedAppointment.isCheckedIn()) {

            throw new IllegalStateException(
                    "Patient must check in before consultation."
            );
        }

        // Verify strict hospital-level isolation.
        if (verifiedAppointment.getDepartment() == null
                || verifiedAppointment.getDepartment().getHospital() == null
                || !doctor.getHospital().getId().equals(
                verifiedAppointment.getDepartment()
                        .getHospital().getId())) {

            throw new SecurityException(
                    "You cannot access patients from another hospital."
            );
        }

        // Verify the queue token exists.
        QueueToken queueToken = queueTokenRepository
                .findByAppointment(verifiedAppointment)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "No queue token exists for this appointment."
                        ));

        // Verify queue token belongs to this patient.
        if (queueToken.getPatient() == null
                || !queueToken.getPatient().getId().equals(patient.getId())) {

            throw new SecurityException(
                    "Queue token does not belong to this patient."
            );
        }

        // Consultation must be active.
        if (!"IN_PROGRESS".equals(queueToken.getStatus())) {

            throw new IllegalStateException(
                    "Medical records can only be created during an active consultation."
            );
        }

        // IMPORTANT:
        // Do not restrict the doctor to the original appointment department
        // or the doctor assigned to the original queue token.
        // Any approved doctor belonging to this same hospital may
        // create a separate consultation record.

        MedicalRecord record = new MedicalRecord();

        record.setDoctor(doctor);
        record.setPatient(patient);
        record.setAppointment(verifiedAppointment);

        record.setSymptoms(symptoms.trim());
        record.setDiagnosis(diagnosis.trim());

        record.setClinicalNotes(
                clinicalNotes == null ? null : clinicalNotes.trim()
        );

        record.setAllergies(
                allergies == null ? null : allergies.trim()
        );

        record.setMedicalHistory(
                medicalHistory == null ? null : medicalHistory.trim()
        );

        record.setConsultationDate(LocalDateTime.now());

        return medicalRecordRepository.save(record);
    }

    // Get a patient's medical records.
    @Transactional(readOnly = true)
    public List<MedicalRecord> getPatientRecords(Patient patient) {

        return medicalRecordRepository
                .findByPatientOrderByConsultationDateDesc(patient);
    }

    // Get records created by a particular doctor.
    @Transactional(readOnly = true)
    public List<MedicalRecord> getDoctorRecords(Doctor doctor) {

        return medicalRecordRepository
                .findByDoctorOrderByConsultationDateDesc(doctor);
    }

    // Get all records for a patient within a specific hospital.
    @Transactional(readOnly = true)
    public List<MedicalRecord> getPatientRecordsByHospital(
            Long patientId,
            Long hospitalId) {

        return medicalRecordRepository
                .findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
                        patientId,
                        hospitalId
                );
    }
}
