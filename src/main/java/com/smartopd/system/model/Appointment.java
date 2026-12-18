
package com.smartopd.system.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    // Doctor selected by the patient.
    // Nullable for compatibility with existing appointments.
    @ManyToOne
    @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    private LocalDate appointmentDate;

    private LocalTime appointmentTime;

    /*
     * Appointment statuses:
     *
     * PENDING_PAYMENT
     * CONFIRMED
     * PAYMENT_FAILED
     * EXPIRED
     * CANCELLED
     *
     * Existing BOOKED appointments remain compatible.
     */
    private String status = "BOOKED";

    /*
     * Temporary reservation expiry.
     * The slot is reserved only until this time
     * while payment is pending.
     */
    private LocalDateTime paymentExpiresAt;

    // Secure QR check-in token.
    // Must remain null until payment is verified.
    @Column(unique = true, length = 100)
    private String qrToken;

    // QR check-in tracking.
    private boolean checkedIn = false;

    private LocalDateTime checkInTime;

    // Leave-home alert settings.
    private Integer estimatedTravelMinutes;

    private LocalDateTime suggestedDepartureTime;

    private boolean leaveHomeAlertSent = false;

    private LocalDateTime leaveHomeAlertSentAt;

    // ==========================================
    // GETTERS AND SETTERS
    // ==========================================

    public Long getId() {
        return id;
    }

    public Patient getPatient() {
        return patient;
    }

    public void setPatient(Patient patient) {
        this.patient = patient;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public void setDoctor(Doctor doctor) {
        this.doctor = doctor;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public void setAppointmentDate(LocalDate appointmentDate) {
        this.appointmentDate = appointmentDate;
    }

    public LocalTime getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(LocalTime appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getPaymentExpiresAt() {
        return paymentExpiresAt;
    }

    public void setPaymentExpiresAt(LocalDateTime paymentExpiresAt) {
        this.paymentExpiresAt = paymentExpiresAt;
    }

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }

    public boolean isCheckedIn() {
        return checkedIn;
    }

    public void setCheckedIn(boolean checkedIn) {
        this.checkedIn = checkedIn;
    }

    public LocalDateTime getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(LocalDateTime checkInTime) {
        this.checkInTime = checkInTime;
    }

    public Integer getEstimatedTravelMinutes() {
        return estimatedTravelMinutes;
    }

    public void setEstimatedTravelMinutes(Integer estimatedTravelMinutes) {
        this.estimatedTravelMinutes = estimatedTravelMinutes;
    }

    public LocalDateTime getSuggestedDepartureTime() {
        return suggestedDepartureTime;
    }

    public void setSuggestedDepartureTime(
            LocalDateTime suggestedDepartureTime) {
        this.suggestedDepartureTime = suggestedDepartureTime;
    }

    public boolean isLeaveHomeAlertSent() {
        return leaveHomeAlertSent;
    }

    public void setLeaveHomeAlertSent(boolean leaveHomeAlertSent) {
        this.leaveHomeAlertSent = leaveHomeAlertSent;
    }

    public LocalDateTime getLeaveHomeAlertSentAt() {
        return leaveHomeAlertSentAt;
    }

    public void setLeaveHomeAlertSentAt(
            LocalDateTime leaveHomeAlertSentAt) {
        this.leaveHomeAlertSentAt = leaveHomeAlertSentAt;
    }
}
