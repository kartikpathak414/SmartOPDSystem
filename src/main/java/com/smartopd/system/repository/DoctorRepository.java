
package com.smartopd.system.repository;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    Optional<Doctor> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Doctor> findByHospital(Hospital hospital);

    List<Doctor> findByHospitalAndStatus(
            Hospital hospital, String status);

    List<Doctor> findByHospitalAndDepartmentId(
            Hospital hospital, Long departmentId);

    // Find approved doctors in a selected hospital and department.
    List<Doctor> findByHospitalAndDepartmentIdAndStatusOrderByFullNameAsc(
            Hospital hospital,
            Long departmentId,
            String status
    );

    // Find a doctor only if they belong to the given hospital.
    Optional<Doctor> findByIdAndHospital(
            Long id, Hospital hospital);

    // Find a doctor only within the specified hospital and department.
    Optional<Doctor> findByIdAndHospitalAndDepartmentId(
            Long id,
            Hospital hospital,
            Long departmentId
    );

    // Find the logged-in doctor within their hospital and department.
    Optional<Doctor> findByEmailAndHospitalAndDepartmentId(
            String email,
            Hospital hospital,
            Long departmentId
    );

    // Find an approved doctor within their hospital and department.
    Optional<Doctor> findByEmailAndHospitalAndDepartmentIdAndStatus(
            String email,
            Hospital hospital,
            Long departmentId,
            String status
    );
}
