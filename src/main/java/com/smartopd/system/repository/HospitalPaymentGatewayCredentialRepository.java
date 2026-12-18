
package com.smartopd.system.repository;

import com.smartopd.system.model.HospitalPaymentGatewayCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface HospitalPaymentGatewayCredentialRepository
        extends JpaRepository<HospitalPaymentGatewayCredential, Long> {

    Optional<HospitalPaymentGatewayCredential> findByGatewayId(Long gatewayId);

    boolean existsByGatewayId(Long gatewayId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM HospitalPaymentGatewayCredential c
            WHERE c.gateway.id = :gatewayId
            """)
    Optional<HospitalPaymentGatewayCredential> findByGatewayIdForUpdate(
            @Param("gatewayId") Long gatewayId
    );
}
