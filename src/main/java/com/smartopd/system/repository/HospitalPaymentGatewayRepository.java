
package com.smartopd.system.repository;

import com.smartopd.system.model.HospitalPaymentGateway;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalPaymentGatewayRepository
        extends JpaRepository<HospitalPaymentGateway, Long> {

    // ==========================================
    // ALL HOSPITAL GATEWAYS
    // ==========================================

    List<HospitalPaymentGateway> findByHospitalId(Long hospitalId);

    // ==========================================
    // SPECIFIC GATEWAY
    // ==========================================

    Optional<HospitalPaymentGateway> findByHospitalIdAndProvider(
            Long hospitalId,
            String provider
    );

    boolean existsByHospitalIdAndProvider(
            Long hospitalId,
            String provider
    );

    // ==========================================
    // FIND GATEWAY BY ID AND HOSPITAL
    // NON-LOCKING QUERY
    // ==========================================

    Optional<HospitalPaymentGateway> findByIdAndHospitalId(
            Long id,
            Long hospitalId
    );

    // ==========================================
    // ACTIVE AND VERIFIED GATEWAYS
    // ==========================================

    List<HospitalPaymentGateway>
    findByHospitalIdAndEnabledTrueAndVerificationStatus(
            Long hospitalId,
            String verificationStatus
    );

    // ==========================================
    // GATEWAY LOCKING
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT g
            FROM HospitalPaymentGateway g
            WHERE g.hospital.id = :hospitalId
            AND g.provider = :provider
            """)
    Optional<HospitalPaymentGateway> findByHospitalIdAndProviderForUpdate(
            @Param("hospitalId") Long hospitalId,
            @Param("provider") String provider
    );

    // ==========================================
    // LOCK A SPECIFIC GATEWAY BY DATABASE ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT g
            FROM HospitalPaymentGateway g
            WHERE g.id = :gatewayId
            AND g.hospital.id = :hospitalId
            """)
    Optional<HospitalPaymentGateway> findByIdAndHospitalIdForUpdate(
            @Param("gatewayId") Long gatewayId,
            @Param("hospitalId") Long hospitalId
    );
}
