
package com.smartopd.system.repository;

import com.smartopd.system.model.Staff;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Department;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Long> {

    // Find all staff belonging to a hospital
    List<Staff> findByHospital(Hospital hospital);

    // Find staff by hospital and employment status
    List<Staff> findByHospitalAndEmploymentStatus(
            Hospital hospital,
            String employmentStatus
    );

    // Find a specific staff member within a hospital
    Optional<Staff> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    // Find staff by hospital and email
    Optional<Staff> findByHospitalAndEmail(
            Hospital hospital,
            String email
    );

    // Find enabled staff accounts by email (case-insensitive)
    List<Staff> findByEmailIgnoreCaseAndLoginEnabledTrue(
            String email
    );

    // Count enabled staff accounts with the same email
    long countByEmailIgnoreCaseAndLoginEnabledTrue(
            String email
    );

    // Count all staff in a hospital
    long countByHospital(Hospital hospital);

    // Count staff by hospital and employment status
    long countByHospitalAndEmploymentStatus(
            Hospital hospital,
            String employmentStatus
    );

    // Search staff by designation within a hospital
    List<Staff> findByHospitalAndDesignationContainingIgnoreCase(
            Hospital hospital,
            String designation
    );

    // Find staff assigned to a particular department
    List<Staff> findByHospitalAndDepartment(
            Hospital hospital,
            Department department
    );

    // Find active staff in a particular department
    List<Staff> findByHospitalAndDepartmentAndEmploymentStatus(
            Hospital hospital,
            Department department,
            String employmentStatus
    );

    // Find a staff member by ID, hospital and department
    Optional<Staff> findByIdAndHospitalAndDepartment(
            Long id,
            Hospital hospital,
            Department department
    );

    // Find enabled finance staff by department and role
    List<Staff> findByHospitalAndDepartmentAndStaffRoleAndLoginEnabledTrue(
            Hospital hospital,
            Department department,
            String staffRole
    );

    // Find all staff assigned to a hospital department
    long countByHospitalAndDepartment(
            Hospital hospital,
            Department department
    );
}
