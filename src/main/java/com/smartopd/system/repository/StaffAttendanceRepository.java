
package com.smartopd.system.repository;

import com.smartopd.system.model.StaffAttendance;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Staff;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StaffAttendanceRepository
        extends JpaRepository<StaffAttendance, Long> {

    List<StaffAttendance> findByHospital(Hospital hospital);

    List<StaffAttendance> findByHospitalAndAttendanceDate(
            Hospital hospital,
            LocalDate attendanceDate
    );

    List<StaffAttendance> findByStaff(Staff staff);

    Optional<StaffAttendance> findByStaffAndAttendanceDate(
            Staff staff,
            LocalDate attendanceDate
    );

    Optional<StaffAttendance> findByIdAndHospital(
            Long id,
            Hospital hospital
    );

    long countByHospitalAndAttendanceDateAndStatus(
            Hospital hospital,
            LocalDate attendanceDate,
            String status
    );
}
