
package com.smartopd.system.repository;

import com.smartopd.system.model.PaymentWebhookEvent;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentWebhookEventRepository
        extends JpaRepository<PaymentWebhookEvent, Long> {

    Optional<PaymentWebhookEvent> findByGatewayProviderAndGatewayEventId(
            String gatewayProvider,
            String gatewayEventId
    );

    boolean existsByGatewayProviderAndGatewayEventId(
            String gatewayProvider,
            String gatewayEventId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT e
            FROM PaymentWebhookEvent e
            WHERE e.gatewayProvider = :provider
            AND e.gatewayEventId = :eventId
            """)
    Optional<PaymentWebhookEvent> findByProviderAndEventIdForUpdate(
            @Param("provider") String provider,
            @Param("eventId") String eventId
    );
}
