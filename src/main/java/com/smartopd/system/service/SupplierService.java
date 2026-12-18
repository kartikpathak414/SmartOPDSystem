
package com.smartopd.system.service;

import com.smartopd.system.model.Supplier;
import com.smartopd.system.model.Hospital;

import com.smartopd.system.repository.SupplierRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;

    public SupplierService(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
    }

    // Register a new supplier
    @Transactional
    public Supplier addSupplier(
            String supplierName,
            String supplierCode,
            String email,
            String phone,
            String address,
            String contactPerson,
            Hospital hospital) {

        validateHospital(hospital);

        if (supplierName == null || supplierName.isBlank()) {
            throw new RuntimeException("Supplier name is required.");
        }

        if (supplierCode == null || supplierCode.isBlank()) {
            throw new RuntimeException("Supplier code is required.");
        }

        String cleanCode = supplierCode.trim();

        if (supplierRepository.findByHospitalAndSupplierCode(
                hospital, cleanCode).isPresent()) {
            throw new RuntimeException(
                    "Supplier code already exists in this hospital.");
        }

        Supplier supplier = new Supplier();

        supplier.setSupplierName(supplierName.trim());
        supplier.setSupplierCode(cleanCode);
        supplier.setEmail(email);
        supplier.setPhone(phone);
        supplier.setAddress(address);
        supplier.setContactPerson(contactPerson);
        supplier.setStatus("ACTIVE");
        supplier.setHospital(hospital);

        return supplierRepository.save(supplier);
    }

    // Get all suppliers
    @Transactional(readOnly = true)
    public List<Supplier> getHospitalSuppliers(Hospital hospital) {

        validateHospital(hospital);

        return supplierRepository.findByHospital(hospital);
    }

    // Get active suppliers
    @Transactional(readOnly = true)
    public List<Supplier> getActiveSuppliers(Hospital hospital) {

        validateHospital(hospital);

        return supplierRepository.findByHospitalAndStatus(
                hospital, "ACTIVE");
    }

    // Get supplier by ID
    @Transactional(readOnly = true)
    public Supplier getSupplierById(
            Long supplierId,
            Hospital hospital) {

        validateHospital(hospital);

        return supplierRepository.findByIdAndHospital(
                        supplierId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Supplier not found."));
    }

    // Update supplier details
    @Transactional
    public Supplier updateSupplier(
            Long supplierId,
            String supplierName,
            String email,
            String phone,
            String address,
            String contactPerson,
            Hospital hospital) {

        Supplier supplier = getSupplierById(supplierId, hospital);

        if (supplierName == null || supplierName.isBlank()) {
            throw new RuntimeException("Supplier name is required.");
        }

        supplier.setSupplierName(supplierName.trim());
        supplier.setEmail(email);
        supplier.setPhone(phone);
        supplier.setAddress(address);
        supplier.setContactPerson(contactPerson);

        return supplierRepository.save(supplier);
    }

    // Activate or deactivate supplier
    @Transactional
    public Supplier updateSupplierStatus(
            Long supplierId,
            String status,
            Hospital hospital) {

        if (!List.of("ACTIVE", "INACTIVE").contains(status)) {
            throw new RuntimeException("Invalid supplier status.");
        }

        Supplier supplier = getSupplierById(supplierId, hospital);

        supplier.setStatus(status);

        return supplierRepository.save(supplier);
    }

    // Count suppliers
    @Transactional(readOnly = true)
    public long countSuppliers(Hospital hospital) {

        validateHospital(hospital);

        return supplierRepository.countByHospital(hospital);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
