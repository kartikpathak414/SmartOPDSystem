
package com.smartopd.system.repository;

import com.smartopd.system.model.VerificationDocument;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationDocumentRepository
        extends JpaRepository<VerificationDocument, Long> {

    List<VerificationDocument> findByHospitalId(Long hospitalId);

    List<VerificationDocument> findByDoctorId(Long doctorId);

    List<VerificationDocument> findByVerificationStatus(String status);

    List<VerificationDocument> findByApplicantType(String applicantType);
}
