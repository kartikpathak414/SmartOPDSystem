
package com.smartopd.system.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "hospital_payment_gateways",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_hospital_gateway_provider",
                        columnNames = {"hospital_id", "provider"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_gateway_hospital",
                        columnList = "hospital_id"
                ),
                @Index(
                        name = "idx_gateway_status",
                        columnList = "verification_status, enabled"
                )
        }
)
public class HospitalPaymentGateway {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==========================================
    // HOSPITAL
    // ==========================================

    // One hospital can configure multiple gateways.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    // ==========================================
    // GATEWAY CONFIGURATION
    // ==========================================

    // RAZORPAY, CASHFREE, PAYU, PHONEPE, OTHER
    @Column(nullable = false, length = 40)
    private String provider;

    @Column(length = 150)
    private String merchantAccountId;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    // ==========================================
    // PAYMENT METHODS
    // ==========================================

    @Column(nullable = false)
    private boolean upiEnabled = false;

    @Column(nullable = false)
    private boolean cardsEnabled = false;

    @Column(nullable = false)
    private boolean netBankingEnabled = false;

    @Column(nullable = false)
    private boolean bankTransferEnabled = false;

    // ==========================================
    // VERIFICATION AND ACTIVATION
    // ==========================================

    // PENDING, VERIFIED, REJECTED
    @Column(nullable = false, length = 30)
    private String verificationStatus = "PENDING";

    @Column(nullable = false)
    private boolean enabled = false;

    // Must be set only after provider capability is verified.
    @Column(nullable = false)
    private boolean directSettlementSupported = false;

    private LocalDateTime verifiedAt;

    // ==========================================
    // TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // ==========================================
    // GETTERS AND SETTERS
    // ==========================================

    public Long getId() {
        return id;
    }

    public Hospital getHospital() {
        return hospital;
    }

    public void setHospital(Hospital hospital) {
        this.hospital = hospital;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getMerchantAccountId() {
        return merchantAccountId;
    }

    public void setMerchantAccountId(String merchantAccountId) {
        this.merchantAccountId = merchantAccountId;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public boolean isUpiEnabled() {
        return upiEnabled;
    }

    public void setUpiEnabled(boolean upiEnabled) {
        this.upiEnabled = upiEnabled;
    }

    public boolean isCardsEnabled() {
        return cardsEnabled;
    }

    public void setCardsEnabled(boolean cardsEnabled) {
        this.cardsEnabled = cardsEnabled;
    }

    public boolean isNetBankingEnabled() {
        return netBankingEnabled;
    }

    public void setNetBankingEnabled(boolean netBankingEnabled) {
        this.netBankingEnabled = netBankingEnabled;
    }

    public boolean isBankTransferEnabled() {
        return bankTransferEnabled;
    }

    public void setBankTransferEnabled(boolean bankTransferEnabled) {
        this.bankTransferEnabled = bankTransferEnabled;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isDirectSettlementSupported() {
        return directSettlementSupported;
    }

    public void setDirectSettlementSupported(
            boolean directSettlementSupported) {
        this.directSettlementSupported = directSettlementSupported;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
