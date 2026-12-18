
package com.smartopd.system.repository;
import com.smartopd.system.model.HospitalService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalServiceRepository
        extends JpaRepository<HospitalService, Long> {

    List<HospitalService> findByHospitalId(Long hospitalId);

    List<HospitalService> findByHospitalIdAndActiveTrue(Long hospitalId);

    Optional<HospitalService> findByIdAndHospitalId(
            Long id,
            Long hospitalId
    );

    boolean existsByHospitalIdAndServiceNameIgnoreCase(
            Long hospitalId,
            String serviceName
    );
}
