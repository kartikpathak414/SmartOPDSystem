
package com.smartopd.system.repository;

import com.smartopd.system.model.VerificationResult;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationResultRepository
        extends JpaRepository<VerificationResult, Long> {

    List<VerificationResult> findByHospitalId(Long hospitalId);

    List<VerificationResult> findByDoctorId(Long doctorId);

    List<VerificationResult> findByVerificationStatus(String status);

    List<VerificationResult> findByApplicantType(String applicantType);
}
