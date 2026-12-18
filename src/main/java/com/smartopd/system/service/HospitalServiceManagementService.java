
package com.smartopd.system.service;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.HospitalService;

import com.smartopd.system.repository.HospitalServiceRepository;
import com.smartopd.system.repository.HospitalRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class HospitalServiceManagementService {

    private final HospitalServiceRepository hospitalServiceRepository;
    private final HospitalRepository hospitalRepository;

    public HospitalServiceManagementService(
            HospitalServiceRepository hospitalServiceRepository,
            HospitalRepository hospitalRepository) {

        this.hospitalServiceRepository = hospitalServiceRepository;
        this.hospitalRepository = hospitalRepository;
    }

    // Get all services belonging to a hospital.
    public List<HospitalService> getHospitalServices(Long hospitalId) {

        return hospitalServiceRepository.findByHospitalId(hospitalId);
    }

    // Get only active services.
    public List<HospitalService> getActiveHospitalServices(Long hospitalId) {

        return hospitalServiceRepository
                .findByHospitalIdAndActiveTrue(hospitalId);
    }

    // Add a new hospital-approved service.
    @Transactional
    public HospitalService addService(
            Long hospitalId,
            String serviceName,
            String category,
            String description,
            BigDecimal fee) {

        validateService(serviceName, category, fee);

        if (hospitalServiceRepository
                .existsByHospitalIdAndServiceNameIgnoreCase(
                        hospitalId, serviceName.trim())) {

            throw new IllegalArgumentException(
                    "A service with this name already exists.");
        }

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Hospital not found."));

        HospitalService service = new HospitalService();

        service.setHospital(hospital);
        service.setServiceName(serviceName.trim());
        service.setCategory(category.trim());
        service.setDescription(description);
        service.setFee(fee);
        service.setActive(true);

        return hospitalServiceRepository.save(service);
    }

    // Update an existing hospital service.
    @Transactional
    public HospitalService updateService(
            Long serviceId,
            Long hospitalId,
            String serviceName,
            String category,
            String description,
            BigDecimal fee) {

        validateService(serviceName, category, fee);

        HospitalService service = hospitalServiceRepository
                .findByIdAndHospitalId(serviceId, hospitalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Service not found."));

        boolean duplicate = hospitalServiceRepository
                .existsByHospitalIdAndServiceNameIgnoreCase(
                        hospitalId, serviceName.trim());

        if (duplicate && !service.getServiceName()
                .equalsIgnoreCase(serviceName.trim())) {

            throw new IllegalArgumentException(
                    "Another service with this name already exists.");
        }

        service.setServiceName(serviceName.trim());
        service.setCategory(category.trim());
        service.setDescription(description);
        service.setFee(fee);

        return hospitalServiceRepository.save(service);
    }

    // Activate or deactivate a service.
    @Transactional
    public void updateServiceStatus(
            Long serviceId,
            Long hospitalId,
            boolean active) {

        HospitalService service = hospitalServiceRepository
                .findByIdAndHospitalId(serviceId, hospitalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Service not found."));

        service.setActive(active);

        hospitalServiceRepository.save(service);
    }

    // Validate service details and approved fee.
    private void validateService(
            String serviceName,
            String category,
            BigDecimal fee) {

        if (serviceName == null || serviceName.isBlank()) {
            throw new IllegalArgumentException(
                    "Service name is required.");
        }

        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException(
                    "Service category is required.");
        }

        if (fee == null || fee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Service fee cannot be negative.");
        }
    }
}
