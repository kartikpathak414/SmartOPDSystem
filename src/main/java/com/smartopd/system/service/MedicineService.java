
package com.smartopd.system.service;

import com.smartopd.system.model.Medicine;
import com.smartopd.system.model.Hospital;

import com.smartopd.system.repository.MedicineRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class MedicineService {

    private final MedicineRepository medicineRepository;

    public MedicineService(MedicineRepository medicineRepository) {
        this.medicineRepository = medicineRepository;
    }

    // Add a new medicine
    @Transactional
    public Medicine addMedicine(
            String medicineName,
            String medicineCode,
            String category,
            String manufacturer,
            String batchNumber,
            LocalDate expiryDate,
            Integer availableQuantity,
            Integer reorderLevel,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            String unit,
            Hospital hospital) {

        validateHospital(hospital);

        if (medicineName == null || medicineName.isBlank()) {
            throw new RuntimeException("Medicine name is required.");
        }

        if (medicineCode == null || medicineCode.isBlank()) {
            throw new RuntimeException("Medicine code is required.");
        }

        if (availableQuantity == null || availableQuantity < 0) {
            throw new RuntimeException("Invalid medicine quantity.");
        }

        if (reorderLevel == null || reorderLevel < 0) {
            throw new RuntimeException("Invalid reorder level.");
        }

        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) < 0
                || sellingPrice == null
                || sellingPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("Invalid medicine price.");
        }

        String cleanCode = medicineCode.trim();

        if (medicineRepository.findByHospitalAndMedicineCode(
                hospital, cleanCode).isPresent()) {
            throw new RuntimeException(
                    "Medicine code already exists in this hospital.");
        }

        Medicine medicine = new Medicine();

        medicine.setMedicineName(medicineName.trim());
        medicine.setMedicineCode(cleanCode);
        medicine.setCategory(category);
        medicine.setManufacturer(manufacturer);
        medicine.setBatchNumber(batchNumber);
        medicine.setExpiryDate(expiryDate);
        medicine.setAvailableQuantity(availableQuantity);
        medicine.setReorderLevel(reorderLevel);
        medicine.setPurchasePrice(purchasePrice);
        medicine.setSellingPrice(sellingPrice);
        medicine.setUnit(unit);
        medicine.setStatus("ACTIVE");
        medicine.setHospital(hospital);

        return medicineRepository.save(medicine);
    }

    // Get all medicines
    @Transactional(readOnly = true)
    public List<Medicine> getHospitalMedicines(Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.findByHospital(hospital);
    }

    // Get active medicines
    @Transactional(readOnly = true)
    public List<Medicine> getActiveMedicines(Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.findByHospitalAndStatus(
                hospital, "ACTIVE");
    }

    // Get low-stock medicines
    @Transactional(readOnly = true)
    public List<Medicine> getLowStockMedicines(Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.findLowStockMedicines(hospital);
    }

    // Get medicine by ID
    @Transactional(readOnly = true)
    public Medicine getMedicineById(
            Long medicineId,
            Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.findByIdAndHospital(
                        medicineId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found."));
    }

    // Update medicine details without changing stock
    @Transactional
    public Medicine updateMedicine(
            Long medicineId,
            String medicineName,
            String category,
            String manufacturer,
            String batchNumber,
            LocalDate expiryDate,
            Integer reorderLevel,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            String unit,
            Hospital hospital) {

        Medicine medicine = getMedicineById(medicineId, hospital);

        if (medicineName == null || medicineName.isBlank()) {
            throw new RuntimeException("Medicine name is required.");
        }

        if (reorderLevel == null || reorderLevel < 0) {
            throw new RuntimeException("Invalid reorder level.");
        }

        if (purchasePrice == null
                || purchasePrice.compareTo(BigDecimal.ZERO) < 0
                || sellingPrice == null
                || sellingPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("Invalid medicine price.");
        }

        medicine.setMedicineName(medicineName.trim());
        medicine.setCategory(category);
        medicine.setManufacturer(manufacturer);
        medicine.setBatchNumber(batchNumber);
        medicine.setExpiryDate(expiryDate);
        medicine.setReorderLevel(reorderLevel);
        medicine.setPurchasePrice(purchasePrice);
        medicine.setSellingPrice(sellingPrice);
        medicine.setUnit(unit);

        return medicineRepository.save(medicine);
    }

    // Adjust stock manually
    @Transactional
    public Medicine updateStock(
            Long medicineId,
            Integer newQuantity,
            Hospital hospital) {

        if (newQuantity == null || newQuantity < 0) {
            throw new RuntimeException("Invalid stock quantity.");
        }

        Medicine medicine = getMedicineById(medicineId, hospital);

        medicine.setAvailableQuantity(newQuantity);

        return medicineRepository.save(medicine);
    }

    // Get expired medicines
    @Transactional(readOnly = true)
    public List<Medicine> getExpiredMedicines(Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.findByHospital(hospital)
                .stream()
                .filter(medicine ->
                        medicine.getExpiryDate() != null
                                && medicine.getExpiryDate()
                                .isBefore(LocalDate.now()))
                .toList();
    }

    // Count total medicines
    @Transactional(readOnly = true)
    public long countMedicines(Hospital hospital) {

        validateHospital(hospital);

        return medicineRepository.countByHospital(hospital);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
