
package com.smartopd.system.repository;

import com.smartopd.system.model.InvoiceItem;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceItemRepository
        extends JpaRepository<InvoiceItem, Long> {

    // ==========================================
    // GENERAL INVOICE ITEMS
    // ==========================================

    List<InvoiceItem> findByInvoiceIdOrderByCreatedAtAsc(
            Long invoiceId
    );

    List<InvoiceItem> findByInvoiceIdAndStatusOrderByCreatedAtAsc(
            Long invoiceId,
            String status
    );

    long countByInvoiceId(Long invoiceId);

    // ==========================================
    // HOSPITAL INVOICE ITEMS
    // ==========================================

    List<InvoiceItem> findByInvoiceHospitalIdOrderByCreatedAtDesc(
            Long hospitalId
    );

    // ==========================================
    // DEPARTMENT INVOICE ITEMS
    // ==========================================

    List<InvoiceItem>
    findByDepartmentIdAndInvoiceHospitalIdOrderByCreatedAtDesc(
            Long departmentId,
            Long hospitalId
    );

    List<InvoiceItem>
    findByInvoiceIdAndDepartmentIdAndInvoiceHospitalIdOrderByCreatedAtAsc(
            Long invoiceId,
            Long departmentId,
            Long hospitalId
    );

    List<InvoiceItem>
    findByInvoiceIdAndDepartmentIdAndInvoiceHospitalIdAndStatusOrderByCreatedAtAsc(
            Long invoiceId,
            Long departmentId,
            Long hospitalId,
            String status
    );

    Optional<InvoiceItem>
    findByIdAndDepartmentIdAndInvoiceHospitalId(
            Long itemId,
            Long departmentId,
            Long hospitalId
    );

    long countByDepartmentIdAndInvoiceHospitalId(
            Long departmentId,
            Long hospitalId
    );

    // ==========================================
    // DOCTOR CHARGES
    // ==========================================

    List<InvoiceItem> findByAddedByDoctorIdOrderByCreatedAtDesc(
            Long doctorId
    );

    List<InvoiceItem>
    findByAddedByDoctorIdAndDepartmentIdAndInvoiceHospitalIdOrderByCreatedAtDesc(
            Long doctorId,
            Long departmentId,
            Long hospitalId
    );

    // ==========================================
    // APPOINTMENT BOOKING FEE
    // ==========================================

    boolean existsByInvoiceIdAndCategory(
            Long invoiceId,
            String category
    );

    Optional<InvoiceItem> findByInvoiceIdAndCategory(
            Long invoiceId,
            String category
    );

    List<InvoiceItem>
    findByInvoiceHospitalIdAndCategoryOrderByCreatedAtDesc(
            Long hospitalId,
            String category
    );

    // ==========================================
    // LOCK BOOKING FEE ITEM
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM InvoiceItem i
            WHERE i.id = :itemId
            AND i.invoice.id = :invoiceId
            AND i.invoice.hospital.id = :hospitalId
            """)
    Optional<InvoiceItem> findByIdAndInvoiceAndHospitalForUpdate(
            @Param("itemId") Long itemId,
            @Param("invoiceId") Long invoiceId,
            @Param("hospitalId") Long hospitalId
    );
}
