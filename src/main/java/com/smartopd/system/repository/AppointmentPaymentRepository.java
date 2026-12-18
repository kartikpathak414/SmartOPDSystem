
package com.smartopd.system.repository;

import com.smartopd.system.model.AppointmentPayment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface AppointmentPaymentRepository
        extends JpaRepository<AppointmentPayment, Long> {

    // All payment attempts for an appointment.
    List<AppointmentPayment> findByAppointmentIdOrderByCreatedAtDesc(
            Long appointmentId
    );

    // All payments belonging to a hospital.
    List<AppointmentPayment> findByHospitalIdOrderByCreatedAtDesc(
            Long hospitalId
    );

    // Find payment using gateway order ID.
    Optional<AppointmentPayment> findByGatewayOrderId(
            String gatewayOrderId
    );

    // Find payment using gateway payment ID.
    Optional<AppointmentPayment> findByGatewayPaymentId(
            String gatewayPaymentId
    );

    // Find payment using internal payment ID and patient ownership.
    Optional<AppointmentPayment> findByIdAndPatientId(
            Long id,
            Long patientId
    );

    // Lock a payment while processing gateway verification.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM AppointmentPayment p
            WHERE p.id = :paymentId
            """)
    Optional<AppointmentPayment> findByIdForUpdate(
            @Param("paymentId") Long paymentId
    );

    // Check whether a gateway order already exists.
    boolean existsByGatewayOrderId(String gatewayOrderId);

    // Check whether a gateway payment already exists.
    boolean existsByGatewayPaymentId(String gatewayPaymentId);
}
