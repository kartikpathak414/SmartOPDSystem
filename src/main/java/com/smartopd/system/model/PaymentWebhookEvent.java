
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_webhook_events",
        indexes = {
                @Index(
                        name = "idx_webhook_payment",
                        columnList = "appointment_payment_id"
                ),
                @Index(
                        name = "idx_webhook_status",
                        columnList = "status"
                ),
                @Index(
                        name = "idx_webhook_provider",
                        columnList = "gateway_provider"
                )
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_webhook_provider_event",
                        columnNames = {
                                "gateway_provider",
                                "gateway_event_id"
                        }
                )
        }
)
public class PaymentWebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(name = "gateway_provider", nullable = false, length = 50)
    private String gatewayProvider;

    @NotBlank
    @Column(name = "gateway_event_id", nullable = false, length = 150)
    private String gatewayEventId;

    @Column(name = "event_type", length = 100)
    private String eventType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_payment_id")
    private AppointmentPayment appointmentPayment;

    /*
     * RECEIVED, PROCESSING, PROCESSED, FAILED, IGNORED
     */
    @Column(nullable = false, length = 30)
    private String status = "RECEIVED";

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @PrePersist
    protected void onCreate() {
        if (receivedAt == null) {
            receivedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getGatewayProvider() {
        return gatewayProvider;
    }

    public void setGatewayProvider(String gatewayProvider) {
        this.gatewayProvider = gatewayProvider;
    }

    public String getGatewayEventId() {
        return gatewayEventId;
    }

    public void setGatewayEventId(String gatewayEventId) {
        this.gatewayEventId = gatewayEventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public AppointmentPayment getAppointmentPayment() {
        return appointmentPayment;
    }

    public void setAppointmentPayment(AppointmentPayment appointmentPayment) {
        this.appointmentPayment = appointmentPayment;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
