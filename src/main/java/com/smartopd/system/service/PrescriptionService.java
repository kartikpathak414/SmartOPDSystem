
package com.smartopd.system.service;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.MedicalRecord;
import com.smartopd.system.model.Prescription;
import com.smartopd.system.model.PrescriptionMedicine;

import com.smartopd.system.repository.PrescriptionRepository;
import com.smartopd.system.repository.MedicalRecordRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final MedicalRecordRepository medicalRecordRepository;

    public PrescriptionService(
            PrescriptionRepository prescriptionRepository,
            MedicalRecordRepository medicalRecordRepository) {

        this.prescriptionRepository = prescriptionRepository;
        this.medicalRecordRepository = medicalRecordRepository;
    }

    // Backward-compatible method for existing callers.
    @Transactional
    public Prescription createPrescription(
            Doctor doctor,
            Patient patient,
            Long medicalRecordId,
            String medicineName,
            String dosage,
            String frequency,
            String duration,
            String instructions) {

        return createPrescription(
                doctor,
                patient,
                medicalRecordId,
                Collections.singletonList(medicineName),
                Collections.singletonList(dosage),
                Collections.singletonList(frequency),
                Collections.singletonList(duration),
                Collections.singletonList(instructions),
                null,
                null,
                null,
                null,
                null
        );
    }

    // Create one prescription containing multiple medicines.
    @Transactional
    public Prescription createPrescription(
            Doctor doctor,
            Patient patient,
            Long medicalRecordId,
            List<String> medicineNames,
            List<String> dosages,
            List<String> frequencies,
            List<String> durations,
            List<String> medicineInstructions,
            String diagnosis,
            String clinicalNotes,
            String recommendedTests,
            String advice,
            LocalDate followUpDate) {

        if (doctor == null || patient == null
                || doctor.getId() == null
                || patient.getId() == null) {

            throw new IllegalArgumentException(
                    "Doctor and patient are required."
            );
        }

        // Verify doctor authorization.
        if (!"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {

            throw new SecurityException(
                    "Only approved doctors can issue prescriptions."
            );
        }

        // Verify hospital authorization.
        if (doctor.getHospital() == null
                || doctor.getHospital().getId() == null
                || doctor.getDepartment() == null
                || !"APPROVED".equals(doctor.getHospital().getStatus())) {

            throw new SecurityException(
                    "An approved hospital and department assignment are required."
            );
        }

        if (medicalRecordId == null) {
            throw new IllegalArgumentException(
                    "A medical record is required."
            );
        }

        // Retrieve the patient's actual medical record.
        MedicalRecord record = medicalRecordRepository
                .findByIdAndPatient(medicalRecordId, patient)
                .orElseThrow(() ->
                        new SecurityException(
                                "Medical record not found or not authorized."
                        ));

        // Verify patient ownership.
        if (record.getPatient() == null
                || !record.getPatient().getId().equals(patient.getId())) {

            throw new SecurityException(
                    "Medical record does not belong to this patient."
            );
        }

        // Verify that the record belongs to the same hospital.
        if (record.getDoctor() == null
                || record.getDoctor().getHospital() == null
                || record.getDoctor().getHospital().getId() == null
                || !doctor.getHospital().getId().equals(
                record.getDoctor().getHospital().getId())) {

            throw new SecurityException(
                    "You cannot prescribe for a patient from another hospital."
            );
        }

        // Verify the hospital through the appointment.
        if (record.getAppointment() == null
                || record.getAppointment().getDepartment() == null
                || record.getAppointment().getDepartment().getHospital() == null
                || !doctor.getHospital().getId().equals(
                record.getAppointment()
                        .getDepartment()
                        .getHospital()
                        .getId())) {

            throw new SecurityException(
                    "Medical record does not belong to your hospital."
            );
        }

        // Safely prepare submitted lists.
        List<String> names = medicineNames == null
                ? Collections.emptyList() : medicineNames;

        List<String> doses = dosages == null
                ? Collections.emptyList() : dosages;

        List<String> frequencyValues = frequencies == null
                ? Collections.emptyList() : frequencies;

        List<String> medicineDurations = durations == null
                ? Collections.emptyList() : durations;

        List<String> instructionsList = medicineInstructions == null
                ? Collections.emptyList() : medicineInstructions;

        int rowCount = Math.max(
                Math.max(names.size(), doses.size()),
                Math.max(
                        Math.max(frequencyValues.size(), medicineDurations.size()),
                        instructionsList.size()
                )
        );

        List<PrescriptionMedicine> medicines = new ArrayList<>();

        // Validate and prepare every medicine.
        for (int i = 0; i < rowCount; i++) {

            String name = getValue(names, i);
            String dosage = getValue(doses, i);
            String frequency = getValue(frequencyValues, i);
            String duration = getValue(medicineDurations, i);
            String instructions = getValue(instructionsList, i);

            boolean completelyEmpty =
                    name == null
                            && dosage == null
                            && frequency == null
                            && duration == null
                            && instructions == null;

            if (completelyEmpty) {
                continue;
            }

            if (name == null) {
                throw new IllegalArgumentException(
                        "Medicine name is required for every filled medicine row."
                );
            }

            PrescriptionMedicine medicine = new PrescriptionMedicine();

            medicine.setMedicineName(name);
            medicine.setDosage(dosage);
            medicine.setFrequency(frequency);
            medicine.setDuration(duration);
            medicine.setInstructions(instructions);

            medicines.add(medicine);
        }

        if (medicines.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please add at least one medicine."
            );
        }

        // Create a new prescription.
        Prescription prescription = new Prescription();

        prescription.setPatient(patient);
        prescription.setDoctor(doctor);
        prescription.setMedicalRecord(record);

        // Maintain compatibility with old prescription fields.
        PrescriptionMedicine firstMedicine = medicines.get(0);

        prescription.setMedicineName(firstMedicine.getMedicineName());
        prescription.setDosage(firstMedicine.getDosage());
        prescription.setFrequency(firstMedicine.getFrequency());
        prescription.setDuration(firstMedicine.getDuration());
        prescription.setInstructions(firstMedicine.getInstructions());

        // Prescription-level information.
        prescription.setDiagnosis(clean(diagnosis));
        prescription.setClinicalNotes(clean(clinicalNotes));
        prescription.setRecommendedTests(clean(recommendedTests));
        prescription.setAdvice(clean(advice));
        prescription.setFollowUpDate(followUpDate);

        prescription.setPrescribedAt(LocalDateTime.now());

        // Attach all medicines to this prescription.
        for (PrescriptionMedicine medicine : medicines) {
            prescription.addMedicine(medicine);
        }

        return prescriptionRepository.save(prescription);
    }

    private String getValue(List<String> values, int index) {

        if (index >= values.size()) {
            return null;
        }

        return clean(values.get(index));
    }

    private String clean(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // Get a patient's prescriptions.
    @Transactional(readOnly = true)
    public List<Prescription> getPatientPrescriptions(Patient patient) {

        return prescriptionRepository
                .findByPatientOrderByPrescribedAtDesc(patient);
    }

    // Get prescriptions issued by a doctor.
    @Transactional(readOnly = true)
    public List<Prescription> getDoctorPrescriptions(Doctor doctor) {

        return prescriptionRepository
                .findByDoctorOrderByPrescribedAtDesc(doctor);
    }

    // Get patient prescriptions within a specific hospital.
    @Transactional(readOnly = true)
    public List<Prescription> getPatientPrescriptionsByHospital(
            Long patientId,
            Long hospitalId) {

        return prescriptionRepository
                .findByPatientIdAndDoctorHospitalIdOrderByPrescribedAtDesc(
                        patientId,
                        hospitalId
                );
    }
}
