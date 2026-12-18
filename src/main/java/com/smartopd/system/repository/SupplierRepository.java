
package com.smartopd.system.repository;

import com.smartopd.system.model.Supplier;
import com.smartopd.system.model.Hospital;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    List<Supplier> findByHospital(Hospital hospital);

    Optional<Supplier> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    Optional<Supplier> findByHospitalAndSupplierCode(
            Hospital hospital,
            String supplierCode
    );

    List<Supplier> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );

    long countByHospital(Hospital hospital);
}
