
package com.smartopd.system.repository;

import com.smartopd.system.model.Department;
import com.smartopd.system.model.Hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

@Repository
public interface DepartmentRepository
        extends JpaRepository<Department, Long> {

    boolean existsByName(String name);

    Optional<Department> findByName(String name);

    Optional<Department> findByHospitalAndName(
            Hospital hospital, String name);

    boolean existsByHospitalAndName(
            Hospital hospital, String name);

    List<Department> findByHospital(Hospital hospital);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Department d WHERE d.id = :id")
    Optional<Department> findByIdForUpdate(@Param("id") Long id);
}
