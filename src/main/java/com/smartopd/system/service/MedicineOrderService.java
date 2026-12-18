
package com.smartopd.system.service;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Medicine;
import com.smartopd.system.model.MedicineOrder;
import com.smartopd.system.model.Supplier;

import com.smartopd.system.repository.HospitalRepository;
import com.smartopd.system.repository.MedicineOrderRepository;
import com.smartopd.system.repository.MedicineRepository;
import com.smartopd.system.repository.SupplierRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class MedicineOrderService {

    private final MedicineOrderRepository orderRepository;
    private final MedicineRepository medicineRepository;
    private final SupplierRepository supplierRepository;

    public MedicineOrderService(
            MedicineOrderRepository orderRepository,
            MedicineRepository medicineRepository,
            SupplierRepository supplierRepository) {

        this.orderRepository = orderRepository;
        this.medicineRepository = medicineRepository;
        this.supplierRepository = supplierRepository;
    }

    // Create a medicine purchase order
    @Transactional
    public MedicineOrder createOrder(
            Long medicineId,
            Long supplierId,
            Integer orderedQuantity,
            LocalDate expectedDeliveryDate,
            String notes,
            Hospital hospital) {

        validateHospital(hospital);

        if (orderedQuantity == null || orderedQuantity <= 0) {
            throw new RuntimeException(
                    "Order quantity must be greater than zero.");
        }

        if (expectedDeliveryDate != null
                && expectedDeliveryDate.isBefore(LocalDate.now())) {
            throw new RuntimeException(
                    "Expected delivery date cannot be in the past.");
        }

        Medicine medicine = medicineRepository.findByIdAndHospital(
                        medicineId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found."));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new RuntimeException(
                    "Cannot order an inactive medicine.");
        }

        Supplier supplier = supplierRepository.findByIdAndHospital(
                        supplierId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Supplier not found."));

        if (!"ACTIVE".equalsIgnoreCase(supplier.getStatus())) {
            throw new RuntimeException(
                    "This supplier is inactive.");
        }

        BigDecimal totalAmount = medicine.getPurchasePrice()
                .multiply(BigDecimal.valueOf(orderedQuantity));

        MedicineOrder order = new MedicineOrder();

        order.setHospital(hospital);
        order.setMedicine(medicine);
        order.setSupplier(supplier);
        order.setOrderedQuantity(orderedQuantity);
        order.setTotalAmount(totalAmount);
        order.setOrderDate(LocalDate.now());
        order.setExpectedDeliveryDate(expectedDeliveryDate);
        order.setStatus("PENDING");
        order.setNotes(notes);

        // Stock is NOT increased when an order is created.
        return orderRepository.save(order);
    }

    // Get all orders for a hospital
    @Transactional(readOnly = true)
    public List<MedicineOrder> getHospitalOrders(Hospital hospital) {

        validateHospital(hospital);

        return orderRepository.findByHospital(hospital);
    }

    // Get orders by status
    @Transactional(readOnly = true)
    public List<MedicineOrder> getOrdersByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return orderRepository.findByHospitalAndStatus(
                hospital, status);
    }

    // Get orders from a particular supplier
    @Transactional(readOnly = true)
    public List<MedicineOrder> getOrdersBySupplier(
            Long supplierId,
            Hospital hospital) {

        validateHospital(hospital);

        Supplier supplier = supplierRepository.findByIdAndHospital(
                        supplierId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Supplier not found."));

        return orderRepository.findByHospitalAndSupplier(
                hospital, supplier);
    }

    // Get an order by ID
    @Transactional(readOnly = true)
    public MedicineOrder getOrderById(
            Long orderId,
            Hospital hospital) {

        validateHospital(hospital);

        return orderRepository.findByIdAndHospital(
                        orderId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine order not found."));
    }

    // Confirm delivery and update medicine stock
    @Transactional
    public MedicineOrder receiveOrder(
            Long orderId,
            Hospital hospital) {

        validateHospital(hospital);

        MedicineOrder order = orderRepository.findByIdAndHospital(
                        orderId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine order not found."));

        if (!"PENDING".equalsIgnoreCase(order.getStatus())) {
            throw new RuntimeException(
                    "Only pending orders can be received.");
        }

        Medicine medicine = medicineRepository.findByIdAndHospital(
                        order.getMedicine().getId(), hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found."));

        int currentStock = medicine.getAvailableQuantity() == null
                ? 0 : medicine.getAvailableQuantity();

        int newStock = Math.addExact(
                currentStock, order.getOrderedQuantity());

        medicine.setAvailableQuantity(newStock);

        medicineRepository.save(medicine);

        order.setReceivedDate(LocalDate.now());
        order.setStatus("RECEIVED");

        return orderRepository.save(order);
    }

    // Cancel a pending order
    @Transactional
    public MedicineOrder cancelOrder(
            Long orderId,
            Hospital hospital) {

        validateHospital(hospital);

        MedicineOrder order = orderRepository.findByIdAndHospital(
                        orderId, hospital)
                .orElseThrow(() ->
                        new RuntimeException("Medicine order not found."));

        if (!"PENDING".equalsIgnoreCase(order.getStatus())) {
            throw new RuntimeException(
                    "Only pending orders can be cancelled.");
        }

        order.setStatus("CANCELLED");

        return orderRepository.save(order);
    }

    // Count orders by status
    @Transactional(readOnly = true)
    public long countOrdersByStatus(
            Hospital hospital,
            String status) {

        validateHospital(hospital);

        return orderRepository.countByHospitalAndStatus(
                hospital, status);
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
