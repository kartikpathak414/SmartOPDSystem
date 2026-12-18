
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "hospital_payment_gateway_credentials",
        indexes = {
                @Index(
                        name = "idx_gateway_credential_gateway",
                        columnList = "gateway_id",
                        unique = true
                )
        }
)
public class HospitalPaymentGatewayCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "gateway_id",
            nullable = false,
            unique = true
    )
    private HospitalPaymentGateway gateway;

    @NotBlank
    @Column(name = "encrypted_api_key", nullable = false, columnDefinition = "TEXT")
    private String encryptedApiKey;

    @NotBlank
    @Column(name = "encrypted_api_secret", nullable = false, columnDefinition = "TEXT")
    private String encryptedApiSecret;

    @Column(name = "encrypted_webhook_secret", columnDefinition = "TEXT")
    private String encryptedWebhookSecret;

    @Column(name = "encryption_key_version", nullable = false)
    private String encryptionKeyVersion;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public HospitalPaymentGatewayCredential() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public HospitalPaymentGateway getGateway() {
        return gateway;
    }

    public void setGateway(HospitalPaymentGateway gateway) {
        this.gateway = gateway;
    }

    public String getEncryptedApiKey() {
        return encryptedApiKey;
    }

    public void setEncryptedApiKey(String encryptedApiKey) {
        this.encryptedApiKey = encryptedApiKey;
    }

    public String getEncryptedApiSecret() {
        return encryptedApiSecret;
    }

    public void setEncryptedApiSecret(String encryptedApiSecret) {
        this.encryptedApiSecret = encryptedApiSecret;
    }

    public String getEncryptedWebhookSecret() {
        return encryptedWebhookSecret;
    }

    public void setEncryptedWebhookSecret(String encryptedWebhookSecret) {
        this.encryptedWebhookSecret = encryptedWebhookSecret;
    }

    public String getEncryptionKeyVersion() {
        return encryptionKeyVersion;
    }

    public void setEncryptionKeyVersion(String encryptionKeyVersion) {
        this.encryptionKeyVersion = encryptionKeyVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
