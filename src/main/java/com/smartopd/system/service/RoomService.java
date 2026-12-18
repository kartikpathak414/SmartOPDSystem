
package com.smartopd.system.service;

import com.smartopd.system.model.Room;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Department;

import com.smartopd.system.repository.RoomRepository;
import com.smartopd.system.repository.DepartmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final DepartmentRepository departmentRepository;

    public RoomService(
            RoomRepository roomRepository,
            DepartmentRepository departmentRepository) {

        this.roomRepository = roomRepository;
        this.departmentRepository = departmentRepository;
    }

    // Add a room to a hospital
    @Transactional
    public Room addRoom(
            String roomNumber,
            String roomName,
            String roomType,
            Integer capacity,
            String floor,
            Long departmentId,
            Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }

        if (roomNumber == null || roomNumber.isBlank()) {
            throw new RuntimeException("Room number is required.");
        }

        if (roomName == null || roomName.isBlank()) {
            throw new RuntimeException("Room name is required.");
        }

        if (capacity == null || capacity <= 0) {
            throw new RuntimeException("Room capacity must be greater than zero.");
        }

        String cleanRoomNumber = roomNumber.trim();

        if (roomRepository.existsByHospitalAndRoomNumber(
                hospital, cleanRoomNumber)) {
            throw new RuntimeException(
                    "This room number already exists in your hospital.");
        }

        Room room = new Room();

        room.setRoomNumber(cleanRoomNumber);
        room.setRoomName(roomName.trim());
        room.setRoomType(roomType);
        room.setCapacity(capacity);
        room.setFloor(floor);
        room.setHospital(hospital);
        room.setStatus("AVAILABLE");

        if (departmentId != null) {

            Department department = departmentRepository
                    .findById(departmentId)
                    .orElseThrow(() ->
                            new RuntimeException("Department not found."));

            if (department.getHospital() == null
                    || !hospital.getId().equals(
                    department.getHospital().getId())) {

                throw new RuntimeException(
                        "Department does not belong to your hospital.");
            }

            room.setDepartment(department);
        }

        return roomRepository.save(room);
    }

    // Get all rooms belonging to a hospital
    @Transactional(readOnly = true)
    public List<Room> getHospitalRooms(Hospital hospital) {

        validateHospital(hospital);

        return roomRepository.findByHospital(hospital);
    }

    // Get rooms by status
    @Transactional(readOnly = true)
    public List<Room> getRoomsByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return roomRepository.findByHospitalAndStatus(
                hospital, status);
    }

    // Get rooms by department
    @Transactional(readOnly = true)
    public List<Room> getRoomsByDepartment(
            Hospital hospital,
            Long departmentId) {

        validateHospital(hospital);

        Department department = departmentRepository
                .findById(departmentId)
                .orElseThrow(() ->
                        new RuntimeException("Department not found."));

        if (department.getHospital() == null
                || !hospital.getId().equals(
                department.getHospital().getId())) {

            throw new RuntimeException(
                    "Department does not belong to your hospital.");
        }

        return roomRepository.findByHospitalAndDepartment(
                hospital, department);
    }

    // Update room information
    @Transactional
    public Room updateRoom(
            Long roomId,
            String roomName,
            String roomType,
            Integer capacity,
            String floor,
            Long departmentId,
            Hospital hospital) {

        validateHospital(hospital);

        Room room = roomRepository.findByIdAndHospital(
                        roomId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Room not found."));

        if (roomName == null || roomName.isBlank()) {
            throw new RuntimeException("Room name is required.");
        }

        if (capacity == null || capacity <= 0) {
            throw new RuntimeException("Invalid room capacity.");
        }

        room.setRoomName(roomName.trim());
        room.setRoomType(roomType);
        room.setCapacity(capacity);
        room.setFloor(floor);

        if (departmentId != null) {

            Department department = departmentRepository
                    .findById(departmentId)
                    .orElseThrow(() ->
                            new RuntimeException("Department not found."));

            if (department.getHospital() == null
                    || !hospital.getId().equals(
                    department.getHospital().getId())) {

                throw new RuntimeException(
                        "Department does not belong to your hospital.");
            }

            room.setDepartment(department);

        } else {
            room.setDepartment(null);
        }

        return roomRepository.save(room);
    }

    // Change room status
    @Transactional
    public Room updateRoomStatus(
            Long roomId,
            String status,
            Hospital hospital) {

        validateHospital(hospital);

        if (!List.of(
                "AVAILABLE",
                "OCCUPIED",
                "MAINTENANCE"
        ).contains(status)) {
            throw new RuntimeException("Invalid room status.");
        }

        Room room = roomRepository.findByIdAndHospital(
                        roomId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Room not found."));

        room.setStatus(status);

        return roomRepository.save(room);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}

