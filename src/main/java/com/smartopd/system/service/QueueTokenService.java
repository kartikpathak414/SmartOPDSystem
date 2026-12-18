
package com.smartopd.system.service;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.QueueTokenRepository;
import com.smartopd.system.repository.DepartmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class QueueTokenService {

    private static final int AVERAGE_CONSULTATION_MINUTES = 10;

    private final QueueTokenRepository queueTokenRepository;
    private final DepartmentRepository departmentRepository;

    public QueueTokenService(
            QueueTokenRepository queueTokenRepository,
            DepartmentRepository departmentRepository) {

        this.queueTokenRepository = queueTokenRepository;
        this.departmentRepository = departmentRepository;
    }

    // ==========================================
    // GENERATE QUEUE TOKEN
    // ==========================================

    @Transactional
    public QueueToken generateToken(
            Patient patient,
            Long departmentId,
            Appointment appointment) {

        if (patient == null) {
            throw new IllegalArgumentException("Patient is required.");
        }

        Department department = departmentRepository
                .findByIdForUpdate(departmentId)
                .orElseThrow(() ->
                        new RuntimeException("Department not found"));

        if (appointment != null) {

            if (appointment.getPatient() == null
                    || !appointment.getPatient().getId().equals(patient.getId())
                    || appointment.getDepartment() == null
                    || !appointment.getDepartment().getId().equals(departmentId)) {

                throw new SecurityException(
                        "Appointment does not belong to this patient or department.");
            }

            // Appointment must have verified payment and be confirmed.
            if (!"CONFIRMED".equals(appointment.getStatus())) {
                throw new IllegalStateException(
                        "Queue token can only be generated after verified payment.");
            }

            // Idempotency: return existing token if already generated.
            var existingToken = queueTokenRepository
                    .findByAppointment(appointment);

            if (existingToken.isPresent()) {
                return existingToken.get();
            }
        }

        String prefix = getPrefix(department.getName());

        // Find the highest previously issued number.
        int highestNumber = queueTokenRepository
                .findByDepartment(department)
                .stream()
                .map(QueueToken::getTokenNumber)
                .filter(number -> number != null)
                .filter(number -> number.startsWith(prefix + "-"))
                .map(number -> number.substring(prefix.length() + 1))
                .filter(number -> number.matches("\\d+"))
                .mapToInt(Integer::parseInt)
                .max()
                .orElse(0);

        String nextTokenNumber = prefix + "-"
                + String.format(
                Locale.ROOT,
                "%03d",
                highestNumber + 1
        );

        QueueToken token = new QueueToken();

        token.setPatient(patient);
        token.setDepartment(department);
        token.setAppointment(appointment);
        token.setTokenNumber(nextTokenNumber);

        token.setStatus(
                appointment == null ? "WAITING" : "BOOKED"
        );

        return queueTokenRepository.save(token);
    }

    // Walk-in patient token generation.
    @Transactional
    public QueueToken generateToken(
            Patient patient,
            Long departmentId) {

        return generateToken(patient, departmentId, null);
    }

    // ==========================================
    // PATIENT TOKENS
    // ==========================================

    @Transactional(readOnly = true)
    public List<QueueToken> getPatientTokens(Patient patient) {

        return queueTokenRepository
                .findByPatientOrderByCreatedAtDesc(patient);
    }

    // ==========================================
    // WAITING PATIENTS
    // ==========================================

    @Transactional(readOnly = true)
    public long getPatientsAhead(QueueToken token) {

        if (!"WAITING".equals(token.getStatus())) {
            return 0;
        }

        return queueTokenRepository.countPatientsAhead(
                token.getDepartment(),
                token.getCreatedAt(),
                token.getId()
        );
    }

    // ==========================================
    // ESTIMATED WAITING TIME
    // ==========================================

    @Transactional(readOnly = true)
    public long getEstimatedWaitingMinutes(QueueToken token) {

        if (!"WAITING".equals(token.getStatus())) {
            return 0;
        }

        long patientsAhead = getPatientsAhead(token);

        long waitingMinutes =
                patientsAhead * AVERAGE_CONSULTATION_MINUTES;

        boolean patientInProgress =
                queueTokenRepository.existsByDepartmentAndStatus(
                        token.getDepartment(),
                        "IN_PROGRESS"
                );

        if (patientInProgress) {
            waitingMinutes += AVERAGE_CONSULTATION_MINUTES / 2;
        }

        return waitingMinutes;
    }

    // ==========================================
    // CALL NEXT PATIENT
    // ==========================================

    @Transactional
    public QueueToken callNextPatient(
            Long departmentId,
            Doctor doctor) {

        validateDoctorForDepartment(doctor, departmentId);

        Department department = departmentRepository
                .findByIdForUpdate(departmentId)
                .orElseThrow(() ->
                        new RuntimeException("Department not found"));

        boolean patientInProgress =
                queueTokenRepository.existsByDepartmentAndStatus(
                        department, "IN_PROGRESS");

        if (patientInProgress) {
            throw new RuntimeException(
                    "A patient is already being attended. Complete the current consultation first.");
        }

        QueueToken nextToken = queueTokenRepository
                .findFirstByDepartmentAndStatusOrderByCreatedAtAsc(
                        department, "WAITING")
                .orElseThrow(() ->
                        new RuntimeException("No waiting patients"));

        nextToken.setDoctor(doctor);
        nextToken.setStatus("IN_PROGRESS");

        return queueTokenRepository.save(nextToken);
    }

    // ==========================================
    // COMPLETE CONSULTATION
    // ==========================================

    @Transactional
    public void completePatient(Long tokenId, Doctor doctor) {

        if (doctor == null
                || !"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {

            throw new SecurityException(
                    "Only approved doctors can complete consultations.");
        }

        QueueToken token = queueTokenRepository.findById(tokenId)
                .orElseThrow(() ->
                        new RuntimeException("Token not found"));

        departmentRepository.findByIdForUpdate(
                token.getDepartment().getId()
        ).orElseThrow(() ->
                new RuntimeException("Department not found"));

        if (!"IN_PROGRESS".equals(token.getStatus())) {
            throw new RuntimeException(
                    "Only an in-progress patient can be completed.");
        }

        if (token.getDoctor() == null
                || !token.getDoctor().getId().equals(doctor.getId())) {

            throw new SecurityException(
                    "Only the assigned doctor can complete this consultation.");
        }

        validateDoctorForDepartment(
                doctor,
                token.getDepartment().getId()
        );

        token.setStatus("COMPLETED");

        queueTokenRepository.save(token);
    }

    // ==========================================
    // SKIP PATIENT
    // ==========================================

    @Transactional
    public void skipPatient(Long tokenId) {

        QueueToken token = queueTokenRepository.findById(tokenId)
                .orElseThrow(() ->
                        new RuntimeException("Token not found"));

        departmentRepository.findByIdForUpdate(
                token.getDepartment().getId()
        ).orElseThrow(() ->
                new RuntimeException("Department not found"));

        if (!"WAITING".equals(token.getStatus())) {
            throw new RuntimeException(
                    "Only a waiting patient can be skipped");
        }

        token.setStatus("SKIPPED");

        queueTokenRepository.save(token);
    }

    // ==========================================
    // DOCTOR AUTHORIZATION
    // ==========================================

    private void validateDoctorForDepartment(
            Doctor doctor,
            Long departmentId) {

        if (doctor == null
                || !"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {

            throw new SecurityException(
                    "Only approved doctors can manage patient queues.");
        }

        if (doctor.getHospital() == null
                || !"APPROVED".equals(doctor.getHospital().getStatus())
                || doctor.getDepartment() == null
                || !doctor.getDepartment().getId().equals(departmentId)
                || doctor.getDepartment().getHospital() == null
                || !doctor.getHospital().getId().equals(
                doctor.getDepartment().getHospital().getId())) {

            throw new SecurityException(
                    "You are not authorized to manage this department.");
        }
    }

    // ==========================================
    // DEPARTMENT TOKEN PREFIX
    // ==========================================

    private String getPrefix(String departmentName) {

        String cleanedName = departmentName
                .replaceAll("[^a-zA-Z]", "")
                .toUpperCase(Locale.ROOT);

        if (cleanedName.isEmpty()) {
            return "GEN";
        }

        return cleanedName.substring(
                0,
                Math.min(3, cleanedName.length())
        );
    }
}
