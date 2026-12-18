
package com.smartopd.system.repository;

import com.smartopd.system.model.PatientInvoice;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PatientInvoiceRepository
        extends JpaRepository<PatientInvoice, Long> {

    // ==========================================
    // HOSPITAL INVOICES
    // ==========================================

    List<PatientInvoice> findByHospitalIdOrderByCreatedAtDesc(
            Long hospitalId
    );

    // ==========================================
    // PATIENT INVOICES
    // ==========================================

    List<PatientInvoice> findByPatientIdOrderByCreatedAtDesc(
            Long patientId
    );

    // ==========================================
    // HOSPITAL-SCOPED INVOICE LOOKUP
    // ==========================================

    Optional<PatientInvoice> findByIdAndHospitalId(
            Long id,
            Long hospitalId
    );

    // ==========================================
    // DEPARTMENT INVOICES
    // ==========================================

    @Query("""
            SELECT DISTINCT i
            FROM PatientInvoice i
            WHERE i.hospital.id = :hospitalId
            AND (
                i.department.id = :departmentId
                OR EXISTS (
                    SELECT item.id
                    FROM InvoiceItem item
                    WHERE item.invoice = i
                    AND item.department.id = :departmentId
                )
            )
            ORDER BY i.createdAt DESC
            """)
    List<PatientInvoice> findDepartmentInvoices(
            @Param("hospitalId") Long hospitalId,
            @Param("departmentId") Long departmentId
    );

    // ==========================================
    // INVOICE NUMBER
    // ==========================================

    Optional<PatientInvoice> findByInvoiceNumber(
            String invoiceNumber
    );

    boolean existsByInvoiceNumber(String invoiceNumber);

    // ==========================================
    // APPOINTMENT INVOICE LOOKUP
    // ==========================================

    Optional<PatientInvoice> findByAppointmentId(
            Long appointmentId
    );

    boolean existsByAppointmentId(Long appointmentId);

    Optional<PatientInvoice> findByAppointmentIdAndHospitalId(
            Long appointmentId,
            Long hospitalId
    );

    // ==========================================
    // LOCK INVOICE BY ID AND HOSPITAL
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM PatientInvoice i
            WHERE i.id = :invoiceId
            AND i.hospital.id = :hospitalId
            """)
    Optional<PatientInvoice> findByIdAndHospitalIdForUpdate(
            @Param("invoiceId") Long invoiceId,
            @Param("hospitalId") Long hospitalId
    );

    // ==========================================
    // LOCK INVOICE BY APPOINTMENT AND HOSPITAL
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM PatientInvoice i
            WHERE i.appointment.id = :appointmentId
            AND i.hospital.id = :hospitalId
            """)
    Optional<PatientInvoice> findByAppointmentIdAndHospitalIdForUpdate(
            @Param("appointmentId") Long appointmentId,
            @Param("hospitalId") Long hospitalId
    );
}
