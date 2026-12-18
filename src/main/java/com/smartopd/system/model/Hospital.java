
package com.smartopd.system.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "hospitals")
public class Hospital {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @NotBlank
    @Column(nullable = false)
    private String address;

    @NotBlank
    @Column(nullable = false)
    private String city;

    @NotBlank
    @Column(nullable = false)
    private String phone;

    @Email
    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String status = "PENDING";

    // ==========================================
    // APPOINTMENT BOOKING FEE
    // ==========================================

    @DecimalMin(value = "0.00")
    @Column(
            name = "appointment_booking_fee",
            precision = 12,
            scale = 2,
            nullable = false
    )
    private BigDecimal appointmentBookingFee =
            BigDecimal.ZERO;

    // Controls whether online appointment booking is enabled.
    @Column(nullable = false)
    private boolean onlineBookingEnabled = false;

    private LocalDateTime createdAt = LocalDateTime.now();

    // ==========================================
    // GETTERS AND SETTERS
    // ==========================================

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getAppointmentBookingFee() {
        return appointmentBookingFee;
    }

    public void setAppointmentBookingFee(
            BigDecimal appointmentBookingFee) {

        if (appointmentBookingFee == null
                || appointmentBookingFee.compareTo(BigDecimal.ZERO) < 0) {

            throw new IllegalArgumentException(
                    "Appointment booking fee cannot be negative.");
        }

        this.appointmentBookingFee = appointmentBookingFee;
    }

    public boolean isOnlineBookingEnabled() {
        return onlineBookingEnabled;
    }

    public void setOnlineBookingEnabled(
            boolean onlineBookingEnabled) {

        this.onlineBookingEnabled = onlineBookingEnabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
