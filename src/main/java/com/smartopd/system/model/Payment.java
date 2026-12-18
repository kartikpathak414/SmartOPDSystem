
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payments",
        indexes = {
                @Index(name = "idx_payment_hospital", columnList = "hospital_id"),
                @Index(name = "idx_payment_invoice", columnList = "invoice_id"),
                @Index(name = "idx_payment_status", columnList = "paymentStatus"),
                @Index(name = "idx_payment_department", columnList = "recorded_by_department_id")
        }
)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hospital receiving the payment
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    // Invoice against which payment is made
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private PatientInvoice invoice;

    // Finance employee or cashier who recorded the payment
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_staff_id")
    private Staff recordedByStaff;

    // Department responsible for recording the payment
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_department_id")
    private Department recordedByDepartment;

    @NotNull
    @DecimalMin(value = "0.01")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    // CASH, UPI, CARD, NET_BANKING, ONLINE
    @Column(nullable = false, length = 30)
    private String paymentMethod;

    // PENDING, SUCCESS, FAILED, REFUNDED
    @Column(nullable = false, length = 30)
    private String paymentStatus = "PENDING";

    // Unique gateway reference or hospital receipt reference
    @Column(unique = true, length = 150)
    private String transactionReference;

    @Column(length = 500)
    private String remarks;

    // Time at which payment was successfully received
    private LocalDateTime paymentDate;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Payment() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();

        if ("SUCCESS".equalsIgnoreCase(paymentStatus)
                && paymentDate == null) {
            paymentDate = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Hospital getHospital() {
        return hospital;
    }

    public void setHospital(Hospital hospital) {
        this.hospital = hospital;
    }

    public PatientInvoice getInvoice() {
        return invoice;
    }

    public void setInvoice(PatientInvoice invoice) {
        this.invoice = invoice;
    }

    public Staff getRecordedByStaff() {
        return recordedByStaff;
    }

    public void setRecordedByStaff(Staff recordedByStaff) {
        this.recordedByStaff = recordedByStaff;
    }

    public Department getRecordedByDepartment() {
        return recordedByDepartment;
    }

    public void setRecordedByDepartment(Department recordedByDepartment) {
        this.recordedByDepartment = recordedByDepartment;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
