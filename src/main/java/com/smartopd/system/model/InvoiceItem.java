
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "invoice_items")
public class InvoiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Invoice to which this charge belongs
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private PatientInvoice invoice;

    // Original hospital-approved service
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_service_id")
    private HospitalService hospitalService;

    // Department responsible for this particular charge
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    // Doctor who ordered or added this service
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "added_by_doctor_id")
    private Doctor addedByDoctor;

    // Snapshot of service details at charging time
    @NotBlank
    @Column(nullable = false)
    private String serviceName;

    @NotBlank
    @Column(nullable = false)
    private String category;

    @NotNull
    @DecimalMin(value = "0.00")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private Integer quantity = 1;

    @Column(length = 500)
    private String description;

    // PENDING, PAID, CANCELLED
    @Column(nullable = false)
    private String status = "PENDING";

    private LocalDateTime createdAt;

    public InvoiceItem() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public PatientInvoice getInvoice() {
        return invoice;
    }

    public void setInvoice(PatientInvoice invoice) {
        this.invoice = invoice;
    }

    public HospitalService getHospitalService() {
        return hospitalService;
    }

    public void setHospitalService(HospitalService hospitalService) {
        this.hospitalService = hospitalService;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public Doctor getAddedByDoctor() {
        return addedByDoctor;
    }

    public void setAddedByDoctor(Doctor addedByDoctor) {
        this.addedByDoctor = addedByDoctor;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
