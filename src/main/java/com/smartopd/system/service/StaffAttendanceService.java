
package com.smartopd.system.service;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Staff;
import com.smartopd.system.model.StaffAttendance;

import com.smartopd.system.repository.StaffAttendanceRepository;
import com.smartopd.system.repository.StaffRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class StaffAttendanceService {

    private final StaffAttendanceRepository attendanceRepository;
    private final StaffRepository staffRepository;

    public StaffAttendanceService(
            StaffAttendanceRepository attendanceRepository,
            StaffRepository staffRepository) {

        this.attendanceRepository = attendanceRepository;
        this.staffRepository = staffRepository;
    }

    // Record staff attendance
    @Transactional
    public StaffAttendance markAttendance(
            Long staffId,
            LocalDate attendanceDate,
            LocalTime checkInTime,
            LocalTime checkOutTime,
            String status,
            String shift,
            String remarks,
            Hospital hospital) {

        validateHospital(hospital);

        if (attendanceDate == null) {
            throw new RuntimeException("Attendance date is required.");
        }

        if (attendanceDate.isAfter(LocalDate.now())) {
            throw new RuntimeException(
                    "Attendance cannot be recorded for a future date.");
        }

        validateStatus(status);
        validateTimes(checkInTime, checkOutTime);

        Staff staff = staffRepository.findByIdAndHospital(
                        staffId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Staff member not found."));

        if (!"ACTIVE".equalsIgnoreCase(staff.getEmploymentStatus())) {
            throw new RuntimeException(
                    "Attendance cannot be recorded for inactive staff.");
        }

        if (attendanceRepository.findByStaffAndAttendanceDate(
                staff, attendanceDate).isPresent()) {

            throw new RuntimeException(
                    "Attendance has already been recorded for this staff member today.");
        }

        StaffAttendance attendance = new StaffAttendance();

        attendance.setStaff(staff);
        attendance.setHospital(hospital);
        attendance.setAttendanceDate(attendanceDate);
        attendance.setCheckInTime(checkInTime);
        attendance.setCheckOutTime(checkOutTime);
        attendance.setStatus(status);
        attendance.setShift(shift);
        attendance.setRemarks(remarks);

        return attendanceRepository.save(attendance);
    }

    // Get all attendance records for a hospital
    @Transactional(readOnly = true)
    public List<StaffAttendance> getHospitalAttendance(
            Hospital hospital) {

        validateHospital(hospital);

        return attendanceRepository.findByHospital(hospital);
    }

    // Get attendance for a particular date
    @Transactional(readOnly = true)
    public List<StaffAttendance> getAttendanceByDate(
            Hospital hospital,
            LocalDate date) {

        validateHospital(hospital);

        if (date == null) {
            throw new RuntimeException("Attendance date is required.");
        }

        return attendanceRepository.findByHospitalAndAttendanceDate(
                hospital, date);
    }

    // Get attendance history of an individual staff member
    @Transactional(readOnly = true)
    public List<StaffAttendance> getStaffAttendance(
            Long staffId,
            Hospital hospital) {

        Staff staff = staffRepository.findByIdAndHospital(
                        staffId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Staff member not found."));

        return attendanceRepository.findByStaff(staff);
    }

    // Record or update staff check-out time
    @Transactional
    public StaffAttendance recordCheckOut(
            Long attendanceId,
            LocalTime checkOutTime,
            Hospital hospital) {

        validateHospital(hospital);

        if (checkOutTime == null) {
            throw new RuntimeException("Check-out time is required.");
        }

        StaffAttendance attendance =
                attendanceRepository.findByIdAndHospital(
                                attendanceId, hospital)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Attendance record not found."));

        if (attendance.getCheckInTime() == null) {
            throw new RuntimeException(
                    "Check-in time must be recorded first.");
        }

        if (!checkOutTime.isAfter(attendance.getCheckInTime())) {
            throw new RuntimeException(
                    "Check-out must be after check-in.");
        }

        if (attendance.getCheckOutTime() != null) {
            throw new RuntimeException(
                    "Check-out has already been recorded.");
        }

        attendance.setCheckOutTime(checkOutTime);

        return attendanceRepository.save(attendance);
    }

    // Count attendance by date and status
    @Transactional(readOnly = true)
    public long countAttendance(
            Hospital hospital,
            LocalDate date,
            String status) {

        validateHospital(hospital);

        if (date == null) {
            throw new RuntimeException("Attendance date is required.");
        }

        validateStatus(status);

        return attendanceRepository
                .countByHospitalAndAttendanceDateAndStatus(
                        hospital, date, status);
    }

    private void validateStatus(String status) {

        if (status == null || !List.of(
                "PRESENT",
                "ABSENT",
                "HALF_DAY",
                "LEAVE"
        ).contains(status.toUpperCase())) {

            throw new RuntimeException(
                    "Invalid attendance status.");
        }
    }

    private void validateTimes(
            LocalTime checkInTime,
            LocalTime checkOutTime) {

        if (checkOutTime != null && checkInTime == null) {
            throw new RuntimeException(
                    "Check-in time is required before check-out.");
        }

        if (checkInTime != null && checkOutTime != null
                && !checkOutTime.isAfter(checkInTime)) {

            throw new RuntimeException(
                    "Check-out must be after check-in.");
        }
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
