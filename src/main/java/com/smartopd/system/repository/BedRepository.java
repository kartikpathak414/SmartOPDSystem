
package com.smartopd.system.repository;

import com.smartopd.system.model.Bed;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Room;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BedRepository extends JpaRepository<Bed, Long> {

    List<Bed> findByHospital(Hospital hospital);

    List<Bed> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );

    List<Bed> findByHospitalAndRoom(
            Hospital hospital,
            Room room
    );

    Optional<Bed> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    long countByHospitalAndStatus(
            Hospital hospital,
            String status
    );

    long countByHospital(Hospital hospital);
}
