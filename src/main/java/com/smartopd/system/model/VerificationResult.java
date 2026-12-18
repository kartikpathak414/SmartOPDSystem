
package com.smartopd.system.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "verification_results")
public class VerificationResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // HOSPITAL or DOCTOR
    @Column(nullable = false)
    private String applicantType;

    @ManyToOne
    @JoinColumn(name = "hospital_id")
    private Hospital hospital;

    @ManyToOne
    @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    // AI_VERIFIED, NEEDS_REVIEW, FAILED
    @Column(nullable = false)
    private String verificationStatus = "PENDING";

    // Risk score from 0 to 100
    private Integer riskScore;

    @Column(length = 5000)
    private String aiFindings;

    @Column(length = 3000)
    private String officialSourceFindings;

    private String reviewReason;

    private LocalDateTime checkedAt;

    @PrePersist
    public void prePersist() {
        checkedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getApplicantType() {
        return applicantType;
    }

    public void setApplicantType(String applicantType) {
        this.applicantType = applicantType;
    }

    public Hospital getHospital() {
        return hospital;
    }

    public void setHospital(Hospital hospital) {
        this.hospital = hospital;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public void setDoctor(Doctor doctor) {
        this.doctor = doctor;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public Integer getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(Integer riskScore) {
        this.riskScore = riskScore;
    }

    public String getAiFindings() {
        return aiFindings;
    }

    public void setAiFindings(String aiFindings) {
        this.aiFindings = aiFindings;
    }

    public String getOfficialSourceFindings() {
        return officialSourceFindings;
    }

    public void setOfficialSourceFindings(String officialSourceFindings) {
        this.officialSourceFindings = officialSourceFindings;
    }

    public String getReviewReason() {
        return reviewReason;
    }

    public void setReviewReason(String reviewReason) {
        this.reviewReason = reviewReason;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }
}
