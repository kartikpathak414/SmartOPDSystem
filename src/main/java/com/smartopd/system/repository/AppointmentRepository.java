
package com.smartopd.system.repository;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Doctor;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentRepository
        extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatient(Patient patient);

    Optional<Appointment> findByIdAndPatientAndDepartment(
            Long id,
            Patient patient,
            Department department
    );

    List<Appointment> findByDoctor(Doctor doctor);

    List<Appointment> findByDoctorAndAppointmentDateOrderByAppointmentTimeAsc(
            Doctor doctor,
            LocalDate appointmentDate
    );

    List<Appointment> findByDoctorAndDepartmentAndAppointmentDate(
            Doctor doctor,
            Department department,
            LocalDate appointmentDate
    );

    Optional<Appointment> findByQrToken(String qrToken);

    boolean existsByQrToken(String qrToken);

    List<Appointment> findByAppointmentDate(LocalDate appointmentDate);

    List<Appointment> findByPatientAndAppointmentDate(
            Patient patient,
            LocalDate appointmentDate
    );

    List<Appointment> findByLeaveHomeAlertSentFalseAndCheckedInFalse();

    // ==========================================
    // HOSPITAL ADMIN DASHBOARD QUERIES
    // ==========================================

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.appointmentDate = :today
            ORDER BY a.appointmentTime ASC
            """)
    List<Appointment> findHospitalAppointmentsForToday(
            @Param("hospitalId") Long hospitalId,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT COUNT(DISTINCT a.patient.id)
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            """)
    long countUniquePatientsByHospital(
            @Param("hospitalId") Long hospitalId
    );

    @Query("""
            SELECT COUNT(a)
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            """)
    long countAppointmentsByHospital(
            @Param("hospitalId") Long hospitalId
    );

    @Query("""
            SELECT COUNT(a)
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.appointmentDate = :today
            """)
    long countTodayAppointmentsByHospital(
            @Param("hospitalId") Long hospitalId,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.appointmentDate >= :today
            ORDER BY a.appointmentDate ASC, a.appointmentTime ASC
            """)
    List<Appointment> findUpcomingAppointmentsByHospital(
            @Param("hospitalId") Long hospitalId,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT d.name, COUNT(a)
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            GROUP BY d.id, d.name
            ORDER BY COUNT(a) DESC
            """)
    List<Object[]> getDepartmentAppointmentStatistics(
            @Param("hospitalId") Long hospitalId
    );

    // ==========================================
    // HOSPITAL ANALYTICS
    // ==========================================

    @Query("""
            SELECT a.appointmentDate
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.appointmentDate >= :startDate
            AND a.appointmentDate <= :endDate
            AND a.appointmentDate IS NOT NULL
            """)
    List<LocalDate> findAppointmentDatesByHospitalBetween(
            @Param("hospitalId") Long hospitalId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT a.status, COUNT(a)
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            GROUP BY a.status
            ORDER BY COUNT(a) DESC
            """)
    List<Object[]> getAppointmentStatusStatistics(
            @Param("hospitalId") Long hospitalId
    );

    // ==========================================
    // DAILY, WEEKLY AND MONTHLY APPOINTMENTS
    // ==========================================

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.appointmentDate >= :startDate
            AND a.appointmentDate <= :endDate
            ORDER BY a.appointmentDate DESC, a.appointmentTime ASC
            """)
    List<Appointment> findAppointmentsByHospitalAndDateRange(
            @Param("hospitalId") Long hospitalId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // ==========================================
    // PATIENT DIRECTORY
    // ==========================================

    @Query("""
            SELECT DISTINCT a.patient
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            ORDER BY a.patient.fullName ASC
            """)
    List<Patient> findUniquePatientsByHospital(
            @Param("hospitalId") Long hospitalId
    );

    @Query("""
            SELECT DISTINCT a.patient
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND (
                LOWER(a.patient.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(a.patient.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR a.patient.phone LIKE CONCAT('%', :keyword, '%')
            )
            ORDER BY a.patient.fullName ASC
            """)
    List<Patient> searchPatientsByHospital(
            @Param("hospitalId") Long hospitalId,
            @Param("keyword") String keyword
    );

    @Query("""
            SELECT COUNT(a) > 0
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.patient.id = :patientId
            """)
    boolean patientBelongsToHospital(
            @Param("hospitalId") Long hospitalId,
            @Param("patientId") Long patientId
    );

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.patient.id = :patientId
            ORDER BY a.appointmentDate DESC, a.appointmentTime DESC
            """)
    List<Appointment> findPatientAppointmentsByHospital(
            @Param("hospitalId") Long hospitalId,
            @Param("patientId") Long patientId
    );

    // ==========================================
    // HOSPITAL APPOINTMENT MANAGEMENT
    // ==========================================

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            ORDER BY a.appointmentDate DESC, a.appointmentTime DESC
            """)
    List<Appointment> findAllAppointmentsByHospital(
            @Param("hospitalId") Long hospitalId
    );

    @Query("""
            SELECT a
            FROM Appointment a
            JOIN a.department d
            WHERE d.hospital.id = :hospitalId
            AND a.id = :appointmentId
            """)
    Optional<Appointment> findAppointmentByIdAndHospital(
            @Param("appointmentId") Long appointmentId,
            @Param("hospitalId") Long hospitalId
    );

    // ==========================================
    // LEAVE-HOME ALERTS
    // ==========================================

    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.leaveHomeAlertSent = false
            AND a.checkedIn = false
            AND a.suggestedDepartureTime IS NOT NULL
            AND a.suggestedDepartureTime <= :currentTime
            """)
    List<Appointment> findDueLeaveHomeAlerts(
            @Param("currentTime") LocalDateTime currentTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.leaveHomeAlertSent = false
            AND a.checkedIn = false
            AND a.suggestedDepartureTime IS NOT NULL
            AND a.suggestedDepartureTime <= :currentTime
            """)
    List<Appointment> findDueLeaveHomeAlertsForUpdate(
            @Param("currentTime") LocalDateTime currentTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.qrToken = :qrToken
            """)
    Optional<Appointment> findByQrTokenForUpdate(
            @Param("qrToken") String qrToken
    );

    // ==========================================
    // APPOINTMENT SLOT RESERVATION
    // ==========================================

    @Query("""
            SELECT COUNT(a) > 0
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
            AND a.appointmentDate = :appointmentDate
            AND a.appointmentTime = :appointmentTime
            AND (
                a.status IN ('BOOKED', 'CONFIRMED')
                OR (
                    a.status = 'PENDING_PAYMENT'
                    AND a.paymentExpiresAt IS NOT NULL
                    AND a.paymentExpiresAt > :currentTime
                )
            )
            """)
    boolean existsActiveAppointmentForSlot(
            @Param("doctorId") Long doctorId,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("appointmentTime") LocalTime appointmentTime,
            @Param("currentTime") LocalDateTime currentTime
    );

    // ==========================================
    // EXPIRED PAYMENT RESERVATIONS
    // ==========================================

    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.status = 'PENDING_PAYMENT'
            AND a.paymentExpiresAt IS NOT NULL
            AND a.paymentExpiresAt <= :currentTime
            """)
    List<Appointment> findExpiredPaymentReservations(
            @Param("currentTime") LocalDateTime currentTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.status = 'PENDING_PAYMENT'
            AND a.paymentExpiresAt IS NOT NULL
            AND a.paymentExpiresAt <= :currentTime
            """)
    List<Appointment> findExpiredPaymentReservationsForUpdate(
            @Param("currentTime") LocalDateTime currentTime
    );

    // ==========================================
    // PAYMENT CONFIRMATION LOCKS
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.id = :appointmentId
            """)
    Optional<Appointment> findByIdForUpdate(
            @Param("appointmentId") Long appointmentId
    );

    // Lock an appointment only if it belongs to this patient.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Appointment a
            WHERE a.id = :appointmentId
            AND a.patient.id = :patientId
            """)
    Optional<Appointment> findByIdAndPatientIdForUpdate(
            @Param("appointmentId") Long appointmentId,
            @Param("patientId") Long patientId
    );
}
