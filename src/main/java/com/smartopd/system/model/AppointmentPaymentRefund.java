
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Entity
@Table(
        name = "appointment_payment_refunds",
        indexes = {
                @Index(
                        name = "idx_refund_appointment_payment",
                        columnList = "appointment_payment_id"
                ),
                @Index(
                        name = "idx_refund_hospital",
                        columnList = "hospital_id"
                ),
                @Index(
                        name = "idx_refund_status",
                        columnList = "status"
                )
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_refund_gateway_refund_id",
                        columnNames = "gateway_refund_id"
                ),
                @UniqueConstraint(
                        name = "uk_refund_idempotency_key",
                        columnNames = "idempotency_key"
                )
        }
)
public class AppointmentPaymentRefund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_payment_id", nullable = false)
    private AppointmentPayment appointmentPayment;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    @NotBlank
    @Size(max = 50)
    @Column(name = "gateway_provider", nullable = false, length = 50)
    private String gatewayProvider;

    @NotBlank
    @Size(max = 150)
    @Column(name = "gateway_payment_id", nullable = false, length = 150)
    private String gatewayPaymentId;

    @Size(max = 150)
    @Column(name = "gateway_refund_id", unique = true, length = 150)
    private String gatewayRefundId;

    @NotNull
    @DecimalMin("0.01")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @NotBlank
    @Pattern(regexp = "[A-Z]{3}")
    @Column(nullable = false, length = 10)
    private String currency = "INR";

    /*
     * Allowed statuses:
     * INITIATED, PENDING, PROCESSED, FAILED, UNKNOWN
     *
     * PROCESSED must only be assigned after gateway confirmation.
     */
    @NotBlank
    @Pattern(regexp = "INITIATED|PENDING|PROCESSED|FAILED|UNKNOWN")
    @Column(nullable = false, length = 30)
    private String status = "INITIATED";

    @Size(max = 500)
    @Column(length = 500)
    private String reason;

    @Size(max = 500)
    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @NotBlank
    @Size(max = 100)
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @NotNull
    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();

        if (requestedAt == null) {
            requestedAt = now;
        }

        updatedAt = now;
        normalizeValues();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        normalizeValues();
    }

    private void normalizeValues() {
        if (gatewayProvider != null) {
            gatewayProvider = gatewayProvider.trim()
                    .toUpperCase(Locale.ROOT);
        }

        if (currency != null) {
            currency = currency.trim().toUpperCase(Locale.ROOT);
        }

        if (status != null) {
            status = status.trim().toUpperCase(Locale.ROOT);
        }

        if (gatewayPaymentId != null) {
            gatewayPaymentId = gatewayPaymentId.trim();
        }

        if (gatewayRefundId != null) {
            gatewayRefundId = gatewayRefundId.trim();
        }

        if (idempotencyKey != null) {
            idempotencyKey = idempotencyKey.trim();
        }
    }

    public Long getId() {
        return id;
    }

    public AppointmentPayment getAppointmentPayment() {
        return appointmentPayment;
    }

    public void setAppointmentPayment(AppointmentPayment appointmentPayment) {
        this.appointmentPayment = appointmentPayment;
    }

    public Hospital getHospital() {
        return hospital;
    }

    public void setHospital(Hospital hospital) {
        this.hospital = hospital;
    }

    public String getGatewayProvider() {
        return gatewayProvider;
    }

    public void setGatewayProvider(String gatewayProvider) {
        this.gatewayProvider = gatewayProvider;
    }

    public String getGatewayPaymentId() {
        return gatewayPaymentId;
    }

    public void setGatewayPaymentId(String gatewayPaymentId) {
        this.gatewayPaymentId = gatewayPaymentId;
    }

    public String getGatewayRefundId() {
        return gatewayRefundId;
    }

    public void setGatewayRefundId(String gatewayRefundId) {
        this.gatewayRefundId = gatewayRefundId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        if (amount != null && amount.scale() > 2) {
            throw new IllegalArgumentException(
                    "Refund amount cannot have more than two decimal places."
            );
        }

        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
