
package com.smartopd.system.service;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.*;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class FinanceService {

    private final PatientInvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final PaymentRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final HospitalServiceRepository hospitalServiceRepository;
    private final StaffRepository staffRepository;
    private final DoctorRepository doctorRepository;

    public FinanceService(
            PatientInvoiceRepository invoiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            PaymentRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            HospitalServiceRepository hospitalServiceRepository,
            StaffRepository staffRepository,
            DoctorRepository doctorRepository) {

        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.paymentRepository = paymentRepository;
        this.appointmentRepository = appointmentRepository;
        this.hospitalServiceRepository = hospitalServiceRepository;
        this.staffRepository = staffRepository;
        this.doctorRepository = doctorRepository;
    }

    private static class FinanceUser {
        Hospital hospital;
        Department department;
        Staff staff;
        Doctor doctor;
        String role;

        boolean isManager() {
            return "FINANCE_MANAGER".equals(role);
        }
    }

    private FinanceUser currentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new SecurityException("Please log in first.");
        }

        String email = authentication.getName();

        List<Staff> staffMatches = staffRepository.findAll().stream()
                .filter(s -> s.getEmail() != null
                        && s.getEmail().equalsIgnoreCase(email)
                        && Boolean.TRUE.equals(s.getLoginEnabled()))
                .toList();

        if (staffMatches.size() > 1) {
            throw new SecurityException(
                    "Multiple staff accounts use this email.");
        }

        FinanceUser user = new FinanceUser();

        if (staffMatches.size() == 1) {

            Staff staff = staffMatches.get(0);

            if (!"ACTIVE".equalsIgnoreCase(
                    staff.getEmploymentStatus())) {
                throw new SecurityException(
                        "Your staff account is not active.");
            }

            if (staff.getHospital() == null
                    || staff.getDepartment() == null
                    || staff.getDepartment().getHospital() == null
                    || !staff.getHospital().getId().equals(
                    staff.getDepartment().getHospital().getId())) {
                throw new SecurityException(
                        "Your hospital or department assignment is invalid.");
            }

            if (!"APPROVED".equalsIgnoreCase(
                    staff.getHospital().getStatus())) {
                throw new SecurityException(
                        "Your hospital is not approved.");
            }

            String staffRole = staff.getStaffRole();

            if (staffRole == null) {
                throw new SecurityException(
                        "You do not have a finance role.");
            }

            final String role = staffRole.toUpperCase();

            if (!List.of(
                    "FINANCE_MANAGER",
                    "ACCOUNTANT",
                    "CASHIER",
                    "AUDITOR"
            ).contains(role)) {
                throw new SecurityException(
                        "You do not have a finance role.");
            }

            if (!authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority()
                            .equals("ROLE_" + role))) {
                throw new SecurityException(
                        "Your finance authority does not match your staff role.");
            }

            user.staff = staff;
            user.hospital = staff.getHospital();
            user.department = staff.getDepartment();
            user.role = role;

            return user;
        }

        List<Doctor> doctorMatches = doctorRepository.findAll().stream()
                .filter(d -> d.getEmail() != null
                        && d.getEmail().equalsIgnoreCase(email))
                .toList();

        if (doctorMatches.size() != 1) {
            throw new SecurityException(
                    "Authenticated account could not be verified.");
        }

        Doctor doctor = doctorMatches.get(0);

        if (!"APPROVED".equalsIgnoreCase(doctor.getStatus())
                || doctor.getHospital() == null
                || doctor.getDepartment() == null
                || doctor.getDepartment().getHospital() == null
                || !doctor.getHospital().getId().equals(
                doctor.getDepartment().getHospital().getId())
                || !"APPROVED".equalsIgnoreCase(
                doctor.getHospital().getStatus())) {
            throw new SecurityException(
                    "Doctor must have an approved hospital and department.");
        }

        user.doctor = doctor;
        user.hospital = doctor.getHospital();
        user.department = doctor.getDepartment();
        user.role = "DOCTOR";

        return user;
    }

    private void requireFinanceStaff(FinanceUser user) {
        if (user.staff == null) {
            throw new SecurityException(
                    "This operation is available to authorized finance staff only.");
        }
    }

    private void requireManagerOrAccountant(FinanceUser user) {
        requireFinanceStaff(user);

        if (!user.isManager()
                && !"ACCOUNTANT".equals(user.role)) {
            throw new SecurityException(
                    "Only a Finance Manager or Accountant can perform this operation.");
        }
    }

    private void requireCashier(FinanceUser user) {
        requireFinanceStaff(user);

        if (!user.isManager()
                && !"CASHIER".equals(user.role)) {
            throw new SecurityException(
                    "Only a Cashier or Finance Manager can collect payments.");
        }
    }

    private void requireWritableInvoice(PatientInvoice invoice) {
        if (!"OPEN".equalsIgnoreCase(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Only OPEN invoices can be modified.");
        }
    }

    private PatientInvoice findAccessibleInvoice(
            Long invoiceId,
            FinanceUser user) {

        PatientInvoice invoice = invoiceRepository
                .findByIdAndHospitalId(
                        invoiceId, user.hospital.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Invoice not found."));

        if (!user.isManager()) {

            boolean departmentAccess =
                    invoice.getDepartment() != null
                            && invoice.getDepartment().getId()
                            .equals(user.department.getId());

            if (!departmentAccess) {
                departmentAccess = invoiceItemRepository
                        .findByInvoiceIdOrderByCreatedAtAsc(invoiceId)
                        .stream()
                        .anyMatch(item ->
                                item.getDepartment() != null
                                        && item.getDepartment().getId()
                                        .equals(user.department.getId()));
            }

            if (!departmentAccess) {
                throw new SecurityException(
                        "You cannot access invoices belonging to another department.");
            }
        }

        return invoice;
    }

    private List<InvoiceItem> accessibleItems(
            Long invoiceId,
            FinanceUser user) {

        List<InvoiceItem> items =
                invoiceItemRepository
                        .findByInvoiceIdOrderByCreatedAtAsc(invoiceId);

        if (user.isManager()) {
            return items;
        }

        return items.stream()
                .filter(item -> item.getDepartment() != null
                        && item.getDepartment().getId()
                        .equals(user.department.getId()))
                .toList();
    }

    private List<Payment> accessiblePayments(
            Long invoiceId,
            FinanceUser user) {

        List<Payment> payments =
                paymentRepository
                        .findByInvoiceIdOrderByCreatedAtDesc(invoiceId);

        if (user.isManager()) {
            return payments;
        }

        return payments.stream()
                .filter(payment ->
                        payment.getRecordedByDepartment() != null
                                && payment.getRecordedByDepartment().getId()
                                .equals(user.department.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PatientInvoice> getHospitalInvoices() {

        FinanceUser user = currentUser();
        requireFinanceStaff(user);

        return invoiceRepository
                .findByHospitalIdOrderByCreatedAtDesc(
                        user.hospital.getId())
                .stream()
                .filter(invoice -> {
                    if (user.isManager()) {
                        return true;
                    }

                    return invoice.getDepartment() != null
                            && invoice.getDepartment().getId()
                            .equals(user.department.getId())
                            || invoiceItemRepository
                            .findByInvoiceIdOrderByCreatedAtAsc(
                                    invoice.getId())
                            .stream()
                            .anyMatch(item ->
                                    item.getDepartment() != null
                                            && item.getDepartment().getId()
                                            .equals(user.department.getId()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public PatientInvoice getInvoice(Long invoiceId) {

        FinanceUser user = currentUser();
        requireFinanceStaff(user);

        return findAccessibleInvoice(invoiceId, user);
    }

    @Transactional(readOnly = true)
    public List<InvoiceItem> getInvoiceItems(Long invoiceId) {

        FinanceUser user = currentUser();
        requireFinanceStaff(user);

        findAccessibleInvoice(invoiceId, user);

        return accessibleItems(invoiceId, user);
    }

    @Transactional(readOnly = true)
    public List<Payment> getInvoicePayments(Long invoiceId) {

        FinanceUser user = currentUser();
        requireFinanceStaff(user);

        findAccessibleInvoice(invoiceId, user);

        return accessiblePayments(invoiceId, user);
    }

    public PatientInvoice createInvoiceForAppointment(
            Long appointmentId) {

        FinanceUser user = currentUser();
        requireManagerOrAccountant(user);

        Appointment appointment = appointmentRepository
                .findAppointmentByIdAndHospital(
                        appointmentId, user.hospital.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Appointment not found for your hospital."));

        if (appointment.getDepartment() == null
                || appointment.getDepartment().getHospital() == null
                || !user.hospital.getId().equals(
                appointment.getDepartment().getHospital().getId())) {
            throw new SecurityException(
                    "Appointment department does not belong to your hospital.");
        }

        if (!user.isManager()
                && !user.department.getId().equals(
                appointment.getDepartment().getId())) {
            throw new SecurityException(
                    "You cannot create an invoice for another department.");
        }

        if (appointment.getPatient() == null) {
            throw new IllegalArgumentException(
                    "Appointment does not have a valid patient.");
        }

        if (invoiceRepository.existsByAppointmentId(appointmentId)) {
            throw new IllegalArgumentException(
                    "An invoice already exists for this appointment.");
        }

        PatientInvoice invoice = new PatientInvoice();

        invoice.setHospital(user.hospital);
        invoice.setDepartment(appointment.getDepartment());
        invoice.setPatient(appointment.getPatient());
        invoice.setAppointment(appointment);
        invoice.setInvoiceNumber(generateInvoiceNumber());
        invoice.setTotalAmount(BigDecimal.ZERO);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setBalanceAmount(BigDecimal.ZERO);
        invoice.setPaymentStatus("PENDING");
        invoice.setInvoiceStatus("OPEN");

        return invoiceRepository.save(invoice);
    }

    private String generateInvoiceNumber() {

        String invoiceNumber;

        do {
            invoiceNumber = "INV-" + UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 12)
                    .toUpperCase();
        } while (invoiceRepository.existsByInvoiceNumber(invoiceNumber));

        return invoiceNumber;
    }

    public InvoiceItem addServiceCharge(
            Long invoiceId,
            Long hospitalServiceId,
            Integer quantity,
            String description) {

        FinanceUser user = currentUser();

        if (user.doctor == null) {
            throw new SecurityException(
                    "Only an approved doctor can add a patient service charge.");
        }

        PatientInvoice invoice = invoiceRepository
                .findByIdAndHospitalId(
                        invoiceId, user.hospital.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Invoice not found."));

        if (!"OPEN".equalsIgnoreCase(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Only OPEN invoices can receive new charges.");
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero.");
        }

        HospitalService service = hospitalServiceRepository
                .findByIdAndHospitalId(
                        hospitalServiceId, user.hospital.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Hospital service not found."));

        if (!service.isActive()) {
            throw new IllegalArgumentException(
                    "This service is currently inactive.");
        }

        if (service.getFee() == null
                || service.getFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Invalid hospital service fee.");
        }

        InvoiceItem item = new InvoiceItem();

        item.setInvoice(invoice);
        item.setHospitalService(service);
        item.setServiceName(service.getServiceName());
        item.setCategory(service.getCategory());
        item.setAmount(service.getFee());
        item.setQuantity(quantity);
        item.setDescription(description);
        item.setDepartment(user.department);
        item.setAddedByDoctor(user.doctor);
        item.setStatus("PENDING");

        InvoiceItem savedItem = invoiceItemRepository.save(item);

        recalculateTotals(invoice);

        return savedItem;
    }

    public PatientInvoice finalizeInvoice(Long invoiceId) {

        FinanceUser user = currentUser();
        requireManagerOrAccountant(user);

        PatientInvoice invoice =
                findAccessibleInvoice(invoiceId, user);

        requireWritableInvoice(invoice);

        recalculateTotals(invoice);

        invoice.setInvoiceStatus("FINALIZED");

        return invoiceRepository.save(invoice);
    }

    public PatientInvoice cancelInvoice(Long invoiceId) {

        FinanceUser user = currentUser();
        requireManagerOrAccountant(user);

        PatientInvoice invoice =
                findAccessibleInvoice(invoiceId, user);

        requireWritableInvoice(invoice);

        List<Payment> payments =
                paymentRepository
                        .findByInvoiceIdOrderByCreatedAtDesc(invoiceId);

        boolean hasSuccessfulPayment = payments.stream()
                .anyMatch(payment ->
                        "SUCCESS".equalsIgnoreCase(
                                payment.getPaymentStatus()));

        if (hasSuccessfulPayment) {
            throw new IllegalStateException(
                    "An invoice with successful payments cannot be cancelled directly.");
        }

        invoice.setInvoiceStatus("CANCELLED");
        invoice.setPaymentStatus("CANCELLED");

        return invoiceRepository.save(invoice);
    }

    public void recalculateInvoice(Long invoiceId) {

        FinanceUser user = currentUser();
        requireManagerOrAccountant(user);

        PatientInvoice invoice =
                findAccessibleInvoice(invoiceId, user);

        requireWritableInvoice(invoice);

        recalculateTotals(invoice);
    }

    private void recalculateTotals(PatientInvoice invoice) {

        List<InvoiceItem> items =
                invoiceItemRepository
                        .findByInvoiceIdOrderByCreatedAtAsc(
                                invoice.getId());

        BigDecimal total = BigDecimal.ZERO;

        for (InvoiceItem item : items) {

            if (!"CANCELLED".equalsIgnoreCase(item.getStatus())) {

                BigDecimal amount = item.getAmount() == null
                        ? BigDecimal.ZERO : item.getAmount();

                int quantity = item.getQuantity() == null
                        ? 1 : item.getQuantity();

                if (amount.compareTo(BigDecimal.ZERO) < 0
                        || quantity <= 0) {
                    throw new IllegalStateException(
                            "Invalid invoice charge found.");
                }

                total = total.add(
                        amount.multiply(BigDecimal.valueOf(quantity)));
            }
        }

        List<Payment> payments =
                paymentRepository
                        .findByInvoiceIdOrderByCreatedAtDesc(
                                invoice.getId());

        BigDecimal paid = BigDecimal.ZERO;

        for (Payment payment : payments) {
            if ("SUCCESS".equalsIgnoreCase(
                    payment.getPaymentStatus())) {

                if (payment.getAmount() != null) {
                    paid = paid.add(payment.getAmount());
                }
            }
        }

        if (paid.compareTo(total) > 0) {
            throw new IllegalStateException(
                    "Successful payments exceed the invoice total.");
        }

        invoice.setTotalAmount(total);
        invoice.setPaidAmount(paid);
        invoice.setBalanceAmount(total.subtract(paid));

        updatePaymentStatus(invoice, total, paid);

        invoiceRepository.save(invoice);
    }

    private void updatePaymentStatus(
            PatientInvoice invoice,
            BigDecimal total,
            BigDecimal paid) {

        if ("CANCELLED".equalsIgnoreCase(
                invoice.getInvoiceStatus())) {
            invoice.setPaymentStatus("CANCELLED");
        } else if (total.compareTo(BigDecimal.ZERO) == 0
                || paid.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setPaymentStatus("PENDING");
        } else if (paid.compareTo(total) < 0) {
            invoice.setPaymentStatus("PARTIALLY_PAID");
        } else {
            invoice.setPaymentStatus("PAID");
        }
    }

    private PatientInvoice lockInvoiceForPayment(
            Long invoiceId,
            FinanceUser user,
            BigDecimal amount) {

        PatientInvoice invoice = invoiceRepository
                .findByIdAndHospitalIdForUpdate(
                        invoiceId, user.hospital.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Invoice not found."));

        if (!user.isManager()) {
            boolean hasDepartmentCharge =
                    invoiceItemRepository
                            .findByInvoiceIdOrderByCreatedAtAsc(invoiceId)
                            .stream()
                            .anyMatch(item ->
                                    item.getDepartment() != null
                                            && item.getDepartment().getId()
                                            .equals(user.department.getId()));

            if (!hasDepartmentCharge) {
                throw new SecurityException(
                        "This invoice has no charges for your department.");
            }
        }

        if ("CANCELLED".equalsIgnoreCase(
                invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Cannot accept payment for a cancelled invoice.");
        }

        if (!"OPEN".equalsIgnoreCase(invoice.getInvoiceStatus())
                && !"FINALIZED".equalsIgnoreCase(invoice.getInvoiceStatus())) {
            throw new IllegalStateException(
                    "Invalid invoice status.");
        }

        recalculateTotals(invoice);

        BigDecimal departmentTotal = BigDecimal.ZERO;

        for (InvoiceItem item :
                invoiceItemRepository
                        .findByInvoiceIdOrderByCreatedAtAsc(invoiceId)) {

            if (!"CANCELLED".equalsIgnoreCase(item.getStatus())
                    && (user.isManager()
                    || (item.getDepartment() != null
                    && item.getDepartment().getId()
                    .equals(user.department.getId())))) {

                departmentTotal = departmentTotal.add(
                        item.getAmount().multiply(
                                BigDecimal.valueOf(item.getQuantity())));
            }
        }

        BigDecimal committed = BigDecimal.ZERO;

        for (Payment payment :
                paymentRepository
                        .findByInvoiceIdOrderByCreatedAtDesc(invoiceId)) {

            boolean belongsToUserDepartment =
                    user.isManager()
                            || (payment.getRecordedByDepartment() != null
                            && payment.getRecordedByDepartment().getId()
                            .equals(user.department.getId()));

            if (belongsToUserDepartment
                    && ("SUCCESS".equalsIgnoreCase(
                    payment.getPaymentStatus())
                    || "PENDING".equalsIgnoreCase(
                    payment.getPaymentStatus()))) {

                if (payment.getAmount() != null) {
                    committed = committed.add(payment.getAmount());
                }
            }
        }

        BigDecimal available = departmentTotal.subtract(committed);

        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException(
                    "No outstanding amount is available for payment.");
        }

        if (amount.compareTo(available) > 0) {
            throw new IllegalArgumentException(
                    "Payment exceeds your department's outstanding amount: "
                            + available);
        }

        return invoice;
    }

    private void validatePaymentAmount(BigDecimal amount) {

        if (amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero.");
        }
    }

    public Payment recordCashPayment(
            Long invoiceId,
            BigDecimal amount,
            String remarks) {

        FinanceUser user = currentUser();
        requireCashier(user);
        validatePaymentAmount(amount);

        PatientInvoice invoice =
                lockInvoiceForPayment(invoiceId, user, amount);

        Payment payment = new Payment();

        payment.setHospital(user.hospital);
        payment.setInvoice(invoice);
        payment.setRecordedByStaff(user.staff);
        payment.setRecordedByDepartment(user.department);
        payment.setAmount(amount);
        payment.setPaymentMethod("CASH");
        payment.setPaymentStatus("SUCCESS");
        payment.setTransactionReference(
                "CASH-" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .toUpperCase());
        payment.setRemarks(remarks);

        paymentRepository.save(payment);

        recalculateTotals(invoice);

        return payment;
    }

    public Payment initiateOnlinePayment(
            Long invoiceId,
            BigDecimal amount,
            String paymentMethod,
            String transactionReference) {

        FinanceUser user = currentUser();
        requireCashier(user);
        validatePaymentAmount(amount);

        if (paymentMethod == null
                || !List.of("UPI", "CARD", "NET_BANKING", "ONLINE")
                .contains(paymentMethod.toUpperCase())) {
            throw new IllegalArgumentException(
                    "Unsupported online payment method.");
        }

        if (transactionReference == null
                || transactionReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment gateway reference is required.");
        }

        String reference = transactionReference.trim();

        if (paymentRepository.existsByTransactionReference(reference)) {
            throw new IllegalArgumentException(
                    "This transaction reference already exists.");
        }

        PatientInvoice invoice =
                lockInvoiceForPayment(invoiceId, user, amount);

        Payment payment = new Payment();

        payment.setHospital(user.hospital);
        payment.setInvoice(invoice);
        payment.setRecordedByStaff(user.staff);
        payment.setRecordedByDepartment(user.department);
        payment.setAmount(amount);
        payment.setPaymentMethod(paymentMethod.toUpperCase());
        payment.setPaymentStatus("PENDING");
        payment.setTransactionReference(reference);
        payment.setRemarks(
                "Awaiting payment gateway verification.");

        return paymentRepository.save(payment);
    }
}

