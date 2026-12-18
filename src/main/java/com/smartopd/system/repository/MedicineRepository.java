
package com.smartopd.system.repository;

import com.smartopd.system.model.Medicine;
import com.smartopd.system.model.Hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    List<Medicine> findByHospital(Hospital hospital);

    Optional<Medicine> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    Optional<Medicine> findByHospitalAndMedicineCode(
            Hospital hospital,
            String medicineCode
    );

    @Query("""
        SELECT m FROM Medicine m
        WHERE m.hospital = :hospital
        AND m.availableQuantity <= m.reorderLevel
    """)
    List<Medicine> findLowStockMedicines(
            @Param("hospital") Hospital hospital
    );

    long countByHospital(Hospital hospital);

    List<Medicine> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );
}
