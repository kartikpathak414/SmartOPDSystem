
package com.smartopd.system.service;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.DoctorRoomAssignment;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Room;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.DoctorRoomAssignmentRepository;
import com.smartopd.system.repository.RoomRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class DoctorRoomAssignmentService {

    private final DoctorRoomAssignmentRepository assignmentRepository;
    private final DoctorRepository doctorRepository;
    private final RoomRepository roomRepository;

    public DoctorRoomAssignmentService(
            DoctorRoomAssignmentRepository assignmentRepository,
            DoctorRepository doctorRepository,
            RoomRepository roomRepository) {

        this.assignmentRepository = assignmentRepository;
        this.doctorRepository = doctorRepository;
        this.roomRepository = roomRepository;
    }

    // Assign a doctor to a room
    @Transactional
    public DoctorRoomAssignment assignDoctorToRoom(
            Long doctorId,
            Long roomId,
            LocalDate assignmentDate,
            LocalTime startTime,
            LocalTime endTime,
            String shift,
            Hospital hospital) {

        validateHospital(hospital);

        if (assignmentDate == null) {
            throw new RuntimeException("Assignment date is required.");
        }

        if (startTime == null || endTime == null
                || !endTime.isAfter(startTime)) {
            throw new RuntimeException("Invalid assignment time.");
        }

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new RuntimeException("Doctor not found."));

        if (doctor.getHospital() == null
                || !doctor.getHospital().getId().equals(hospital.getId())) {
            throw new RuntimeException(
                    "Doctor does not belong to this hospital.");
        }

        Room room = roomRepository.findByIdAndHospital(
                        roomId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Room not found."));

        if ("MAINTENANCE".equalsIgnoreCase(room.getStatus())) {
            throw new RuntimeException(
                    "Cannot assign a doctor to a room under maintenance.");
        }

        List<DoctorRoomAssignment> activeAssignments =
                assignmentRepository
                        .findByHospitalAndAssignmentDateAndStatus(
                                hospital, assignmentDate, "ACTIVE");

        for (DoctorRoomAssignment existing : activeAssignments) {

            boolean overlaps =
                    startTime.isBefore(existing.getEndTime())
                            && endTime.isAfter(existing.getStartTime());

            if (!overlaps) {
                continue;
            }

            if (existing.getDoctor().getId().equals(doctorId)) {
                throw new RuntimeException(
                        "This doctor already has an overlapping room assignment.");
            }

            if (existing.getRoom().getId().equals(roomId)) {
                throw new RuntimeException(
                        "This room already has an overlapping doctor assignment.");
            }
        }

        DoctorRoomAssignment assignment = new DoctorRoomAssignment();

        assignment.setDoctor(doctor);
        assignment.setRoom(room);
        assignment.setHospital(hospital);
        assignment.setAssignmentDate(assignmentDate);
        assignment.setStartTime(startTime);
        assignment.setEndTime(endTime);
        assignment.setShift(shift);
        assignment.setStatus("ACTIVE");

        return assignmentRepository.save(assignment);
    }

    // Get all assignments for a hospital
    @Transactional(readOnly = true)
    public List<DoctorRoomAssignment> getHospitalAssignments(
            Hospital hospital) {

        validateHospital(hospital);

        return assignmentRepository.findByHospital(hospital);
    }

    // Get assignments for a particular date
    @Transactional(readOnly = true)
    public List<DoctorRoomAssignment> getAssignmentsByDate(
            Hospital hospital,
            LocalDate date) {

        validateHospital(hospital);

        if (date == null) {
            throw new RuntimeException("Assignment date is required.");
        }

        return assignmentRepository.findByHospitalAndAssignmentDate(
                hospital, date);
    }

    // Get active assignments for a particular date
    @Transactional(readOnly = true)
    public List<DoctorRoomAssignment> getActiveAssignmentsByDate(
            Hospital hospital,
            LocalDate date) {

        validateHospital(hospital);

        if (date == null) {
            throw new RuntimeException("Assignment date is required.");
        }

        return assignmentRepository
                .findByHospitalAndAssignmentDateAndStatus(
                        hospital, date, "ACTIVE");
    }

    // Cancel an assignment
    @Transactional
    public DoctorRoomAssignment cancelAssignment(
            Long assignmentId,
            Hospital hospital) {

        validateHospital(hospital);

        DoctorRoomAssignment assignment =
                assignmentRepository.findByIdAndHospital(
                                assignmentId, hospital)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Assignment not found."));

        assignment.setStatus("CANCELLED");

        return assignmentRepository.save(assignment);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
