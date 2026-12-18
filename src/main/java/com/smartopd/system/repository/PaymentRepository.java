
package com.smartopd.system.repository;

import com.smartopd.system.model.Payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // ==========================================
    // INVOICE PAYMENTS
    // ==========================================

    List<Payment> findByInvoiceIdOrderByCreatedAtDesc(
            Long invoiceId
    );

    List<Payment> findByInvoiceIdAndPaymentStatus(
            Long invoiceId,
            String paymentStatus
    );

    // ==========================================
    // HOSPITAL PAYMENTS
    // ==========================================

    List<Payment> findByHospitalIdOrderByCreatedAtDesc(
            Long hospitalId
    );

    // ==========================================
    // TRANSACTION REFERENCE
    // ==========================================

    Optional<Payment> findByTransactionReference(
            String transactionReference
    );

    boolean existsByTransactionReference(
            String transactionReference
    );

    // ==========================================
    // HOSPITAL-SCOPED TRANSACTION LOOKUP
    // ==========================================

    Optional<Payment> findByTransactionReferenceAndHospitalId(
            String transactionReference,
            Long hospitalId
    );

    boolean existsByTransactionReferenceAndHospitalId(
            String transactionReference,
            Long hospitalId
    );
}
