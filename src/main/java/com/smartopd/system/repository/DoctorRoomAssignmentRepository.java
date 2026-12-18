
package com.smartopd.system.repository;

import com.smartopd.system.model.DoctorRoomAssignment;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Room;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DoctorRoomAssignmentRepository
        extends JpaRepository<DoctorRoomAssignment, Long> {

    List<DoctorRoomAssignment> findByHospital(Hospital hospital);

    List<DoctorRoomAssignment> findByHospitalAndAssignmentDate(
            Hospital hospital,
            LocalDate assignmentDate
    );

    List<DoctorRoomAssignment> findByHospitalAndAssignmentDateAndStatus(
            Hospital hospital,
            LocalDate assignmentDate,
            String status
    );

    List<DoctorRoomAssignment> findByDoctorAndAssignmentDate(
            Doctor doctor,
            LocalDate assignmentDate
    );

    List<DoctorRoomAssignment> findByRoomAndAssignmentDate(
            Room room,
            LocalDate assignmentDate
    );

    Optional<DoctorRoomAssignment> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    List<DoctorRoomAssignment> findByHospitalAndStatus(
            Hospital hospital,
            String status
    );
}
