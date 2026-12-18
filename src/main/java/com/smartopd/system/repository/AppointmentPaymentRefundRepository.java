
package com.smartopd.system.repository;

import com.smartopd.system.model.AppointmentPaymentRefund;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentPaymentRefundRepository
        extends JpaRepository<AppointmentPaymentRefund, Long> {

    List<AppointmentPaymentRefund>
    findByAppointmentPaymentIdOrderByRequestedAtDesc(
            Long appointmentPaymentId
    );

    List<AppointmentPaymentRefund>
    findByHospitalIdOrderByRequestedAtDesc(Long hospitalId);

    Optional<AppointmentPaymentRefund>
    findByGatewayRefundId(String gatewayRefundId);

    Optional<AppointmentPaymentRefund>
    findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByGatewayRefundId(String gatewayRefundId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM AppointmentPaymentRefund r
            WHERE r.id = :refundId
            """)
    Optional<AppointmentPaymentRefund> findByIdForUpdate(
            @Param("refundId") Long refundId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM AppointmentPaymentRefund r
            WHERE r.idempotencyKey = :idempotencyKey
            """)
    Optional<AppointmentPaymentRefund> findByIdempotencyKeyForUpdate(
            @Param("idempotencyKey") String idempotencyKey
    );

    List<AppointmentPaymentRefund>
    findTop100ByStatusInOrderByRequestedAtAsc(
            List<String> statuses
    );
}
