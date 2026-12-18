
package com.smartopd.system.repository;

import com.smartopd.system.model.QueueToken;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface QueueTokenRepository
        extends JpaRepository<QueueToken, Long> {

    List<QueueToken> findByDepartmentAndStatusOrderByCreatedAtAsc(
            Department department, String status);

    List<QueueToken> findByPatientOrderByCreatedAtDesc(
            Patient patient);

    List<QueueToken> findByDepartment(Department department);

    Optional<QueueToken> findByAppointment(Appointment appointment);

    // Check whether appointment already has a token.
    boolean existsByAppointmentId(Long appointmentId);

    // Lock existing appointment token during payment retries.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT q
            FROM QueueToken q
            WHERE q.appointment.id = :appointmentId
            """)
    Optional<QueueToken> findByAppointmentIdForUpdate(
            @Param("appointmentId") Long appointmentId
    );

    long countByDepartment(Department department);

    Optional<QueueToken> findFirstByDepartmentAndStatusOrderByCreatedAtAsc(
            Department department, String status);

    boolean existsByDepartmentAndStatus(
            Department department, String status);

    @Query("""
        SELECT COUNT(q)
        FROM QueueToken q
        WHERE q.department = :department
        AND q.status IN ('WAITING', 'IN_PROGRESS')
        AND (
            q.createdAt < :createdAt
            OR (q.createdAt = :createdAt AND q.id < :tokenId)
        )
        """)
    long countPatientsAhead(
            @Param("department") Department department,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("tokenId") Long tokenId
    );
}
