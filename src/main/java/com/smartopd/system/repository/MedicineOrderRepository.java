
package com.smartopd.system.repository;

import com.smartopd.system.model.MedicineOrder;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Supplier;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MedicineOrderRepository
        extends JpaRepository<MedicineOrder, Long> {

    List<MedicineOrder> findByHospital(Hospital hospital);

    Optional<MedicineOrder> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    List<MedicineOrder> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );

    List<MedicineOrder> findByHospitalAndSupplier(
            Hospital hospital,
            Supplier supplier
    );

    long countByHospitalAndStatus(
            Hospital hospital,
            String status
    );
}
