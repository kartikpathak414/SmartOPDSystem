
package com.smartopd.system.service;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.*;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class BillingService {

    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final HospitalServiceRepository hospitalServiceRepository;
    private final PatientInvoiceRepository patientInvoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final PaymentRepository paymentRepository;

    public BillingService(
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            HospitalServiceRepository hospitalServiceRepository,
            PatientInvoiceRepository patientInvoiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            PaymentRepository paymentRepository) {

        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.hospitalServiceRepository = hospitalServiceRepository;
        this.patientInvoiceRepository = patientInvoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.paymentRepository = paymentRepository;
    }

    // Identify the currently logged-in Hospital Admin
    private Doctor getLoggedInHospitalAdmin() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getPrincipal().equals("anonymousUser")) {
            throw new SecurityException("Please log in first.");
        }

        Doctor admin = doctorRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new SecurityException("Hospital Admin account not found."));

        if (!"HOSPITAL_ADMIN".equals(admin.getRole())
                || admin.getHospital() == null
                || !"APPROVED".equals(admin.getStatus())
                || !"APPROVED".equals(admin.getHospital().getStatus())) {

            throw new SecurityException(
                    "You are not authorized to manage this hospital's billing.");
        }

        return admin;
    }

    // Get the hospital belonging to the logged-in Hospital Admin
    private Hospital getAdminHospital() {
        return getLoggedInHospitalAdmin().getHospital();
    }

    // Create a new patient invoice
    @Transactional
    public PatientInvoice createInvoice(Long patientId) {

        Hospital hospital = getAdminHospital();

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Patient not found."));

        PatientInvoice invoice = new PatientInvoice();

        invoice.setHospital(hospital);
        invoice.setPatient(patient);
        invoice.setInvoiceNumber(
                "INV-" + UUID.randomUUID().toString()
                        .substring(0, 12).toUpperCase());

        invoice.setTotalAmount(BigDecimal.ZERO);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setBalanceAmount(BigDecimal.ZERO);
        invoice.setPaymentStatus("PENDING");
        invoice.setInvoiceStatus("OPEN");

        return patientInvoiceRepository.save(invoice);
    }

    // Add a hospital service charge to a patient's running bill
    @Transactional
    public InvoiceItem addServiceCharge(
            Long invoiceId,
            Long serviceId,
            Integer quantity,
            String description) {

        Hospital hospital = getAdminHospital();

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero.");
        }

        PatientInvoice invoice = patientInvoiceRepository
                .findByIdAndHospitalId(invoiceId, hospital.getId())
                .orElseThrow(() ->
                        new SecurityException("Invoice not found for your hospital."));

        if (!"OPEN".equals(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Charges cannot be added to a finalized invoice.");
        }

        HospitalService service = hospitalServiceRepository
                .findByIdAndHospitalId(serviceId, hospital.getId())
                .orElseThrow(() ->
                        new SecurityException("Service not found for your hospital."));

        if (!service.isActive()) {
            throw new IllegalStateException("This service is inactive.");
        }

        BigDecimal lineTotal = service.getFee()
                .multiply(BigDecimal.valueOf(quantity));

        InvoiceItem item = new InvoiceItem();

        item.setInvoice(invoice);
        item.setHospitalService(service);
        item.setServiceName(service.getServiceName());
        item.setCategory(service.getCategory());
        item.setAmount(lineTotal);
        item.setQuantity(quantity);
        item.setDescription(description);
        item.setStatus("PENDING");

        invoiceItemRepository.save(item);

        updateInvoiceTotals(invoice);

        return item;
    }

    // Recalculate invoice totals using non-cancelled charges
    private void updateInvoiceTotals(PatientInvoice invoice) {

        BigDecimal total = invoiceItemRepository
                .findByInvoiceIdOrderByCreatedAtAsc(invoice.getId())
                .stream()
                .filter(item -> !"CANCELLED".equals(item.getStatus()))
                .map(InvoiceItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paid = invoice.getPaidAmount();

        BigDecimal balance = total.subtract(paid);

        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException(
                    "Invoice balance cannot be negative.");
        }

        invoice.setTotalAmount(total);
        invoice.setBalanceAmount(balance);

        if (balance.compareTo(BigDecimal.ZERO) == 0
                && total.compareTo(BigDecimal.ZERO) > 0) {
            invoice.setPaymentStatus("PAID");
        } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
            invoice.setPaymentStatus("PARTIALLY_PAID");
        } else {
            invoice.setPaymentStatus("PENDING");
        }

        patientInvoiceRepository.save(invoice);
    }

    // Record a payment collected by authorized hospital staff
    @Transactional
    public Payment recordHospitalPayment(
            Long invoiceId,
            BigDecimal amount,
            String paymentMethod,
            String transactionReference,
            String remarks) {

        Hospital hospital = getAdminHospital();

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero.");
        }

        if (paymentMethod == null ||
                !java.util.Set.of("CASH", "UPI", "CARD", "NET_BANKING")
                        .contains(paymentMethod.trim().toUpperCase())) {

            throw new IllegalArgumentException(
                    "Invalid hospital payment method.");
        }

        PatientInvoice invoice = patientInvoiceRepository
                .findByIdAndHospitalId(invoiceId, hospital.getId())
                .orElseThrow(() ->
                        new SecurityException("Invoice not found for your hospital."));

        if (!"OPEN".equals(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "This invoice is not open for payment.");
        }

        if (amount.compareTo(invoice.getBalanceAmount()) > 0) {
            throw new IllegalArgumentException(
                    "Payment cannot exceed the outstanding balance.");
        }

        if (transactionReference != null
                && !transactionReference.isBlank()
                && paymentRepository.existsByTransactionReference(
                transactionReference.trim())) {

            throw new IllegalArgumentException(
                    "This transaction reference already exists.");
        }

        Payment payment = new Payment();

        payment.setHospital(hospital);
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setPaymentMethod(paymentMethod.trim().toUpperCase());
        payment.setPaymentStatus("SUCCESS");
        payment.setPaymentDate(java.time.LocalDateTime.now());
        payment.setTransactionReference(
                transactionReference == null
                        || transactionReference.isBlank()
                        ? null : transactionReference.trim());
        payment.setRemarks(remarks);

        paymentRepository.save(payment);

        invoice.setPaidAmount(
                invoice.getPaidAmount().add(amount));

        updateInvoiceTotals(invoice);

        return payment;
    }

    // Finalize a patient's invoice
    @Transactional
    public PatientInvoice finalizeInvoice(Long invoiceId) {

        Hospital hospital = getAdminHospital();

        PatientInvoice invoice = patientInvoiceRepository
                .findByIdAndHospitalId(invoiceId, hospital.getId())
                .orElseThrow(() ->
                        new SecurityException("Invoice not found for your hospital."));

        if (!"OPEN".equals(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Invoice is already finalized or cancelled.");
        }

        updateInvoiceTotals(invoice);

        invoice.setInvoiceStatus("FINALIZED");

        return patientInvoiceRepository.save(invoice);
    }
}
