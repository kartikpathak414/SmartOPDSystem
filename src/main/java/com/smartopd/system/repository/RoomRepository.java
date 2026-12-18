
package com.smartopd.system.repository;

import com.smartopd.system.model.Room;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Department;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    List<Room> findByHospital(Hospital hospital);

    List<Room> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );

    List<Room> findByHospitalAndDepartment(
            Hospital hospital,
            Department department
    );

    Optional<Room> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    boolean existsByHospitalAndRoomNumber(
            Hospital hospital,
            String roomNumber
    );
}
