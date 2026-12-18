
package com.smartopd.system.service;

import com.smartopd.system.model.Bed;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Room;

import com.smartopd.system.repository.BedRepository;
import com.smartopd.system.repository.RoomRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BedService {

    private final BedRepository bedRepository;
    private final RoomRepository roomRepository;

    public BedService(
            BedRepository bedRepository,
            RoomRepository roomRepository) {

        this.bedRepository = bedRepository;
        this.roomRepository = roomRepository;
    }

    // Add a bed to a hospital room
    @Transactional
    public Bed addBed(
            String bedNumber,
            String bedType,
            Long roomId,
            Hospital hospital) {

        validateHospital(hospital);

        if (bedNumber == null || bedNumber.isBlank()) {
            throw new RuntimeException("Bed number is required.");
        }

        Room room = roomRepository.findByIdAndHospital(
                        roomId, hospital)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Room not found in your hospital."));

        String cleanBedNumber = bedNumber.trim();

        boolean duplicate = bedRepository
                .findByHospitalAndRoom(hospital, room)
                .stream()
                .anyMatch(bed ->
                        bed.getBedNumber().equalsIgnoreCase(
                                cleanBedNumber));

        if (duplicate) {
            throw new RuntimeException(
                    "This bed number already exists in this room.");
        }

        long existingBeds = bedRepository
                .countByHospitalAndStatus(hospital, "AVAILABLE")
                + bedRepository.countByHospitalAndStatus(
                hospital, "OCCUPIED")
                + bedRepository.countByHospitalAndStatus(
                hospital, "MAINTENANCE");

        // Count all beds in this room, regardless of status.
        long roomBedCount = bedRepository
                .findByHospitalAndRoom(hospital, room)
                .size();

        if (roomBedCount >= room.getCapacity()) {
            throw new RuntimeException(
                    "Room capacity has been reached.");
        }

        Bed bed = new Bed();

        bed.setBedNumber(cleanBedNumber);
        bed.setBedType(bedType);
        bed.setHospital(hospital);
        bed.setRoom(room);
        bed.setStatus("AVAILABLE");

        return bedRepository.save(bed);
    }

    // Get all beds of a hospital
    @Transactional(readOnly = true)
    public List<Bed> getHospitalBeds(Hospital hospital) {

        validateHospital(hospital);

        return bedRepository.findByHospital(hospital);
    }

    // Get beds inside a particular room
    @Transactional(readOnly = true)
    public List<Bed> getBedsByRoom(
            Long roomId,
            Hospital hospital) {

        validateHospital(hospital);

        Room room = roomRepository.findByIdAndHospital(
                        roomId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Room not found."));

        return bedRepository.findByHospitalAndRoom(
                hospital, room);
    }

    // Get beds by status
    @Transactional(readOnly = true)
    public List<Bed> getBedsByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return bedRepository.findByHospitalAndStatus(
                hospital, status);
    }

    // Update bed status
    @Transactional
    public Bed updateBedStatus(
            Long bedId,
            String status,
            Hospital hospital) {

        validateHospital(hospital);

        if (!List.of(
                "AVAILABLE",
                "OCCUPIED",
                "MAINTENANCE"
        ).contains(status)) {
            throw new RuntimeException("Invalid bed status.");
        }

        Bed bed = bedRepository.findByIdAndHospital(
                        bedId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Bed not found."));

        bed.setStatus(status);

        return bedRepository.save(bed);
    }

    // Bed availability summary
    @Transactional(readOnly = true)
    public long countBeds(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return bedRepository.countByHospitalAndStatus(
                hospital, status);
    }

    @Transactional(readOnly = true)
    public long countTotalBeds(Hospital hospital) {

        validateHospital(hospital);

        return bedRepository.countByHospital(hospital);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
