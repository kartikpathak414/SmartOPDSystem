package com.smartopd.system.service.payment;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.*;
import com.smartopd.system.service.AppointmentService;
import com.smartopd.system.service.QueueTokenService;

import org.json.JSONObject;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AppointmentPaymentService {

    private final AppointmentPaymentRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final HospitalPaymentGatewayRepository gatewayRepository;
    private final PaymentRepository financePaymentRepository;
    private final PatientInvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;

    private final PaymentGatewayProviderRegistry providerRegistry;
    private final AppointmentService appointmentService;
    private final QueueTokenService queueTokenService;

    private final TransactionTemplate transactionTemplate;

    public AppointmentPaymentService(
            AppointmentPaymentRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            HospitalPaymentGatewayRepository gatewayRepository,
            PaymentRepository financePaymentRepository,
            PatientInvoiceRepository invoiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            PaymentGatewayProviderRegistry providerRegistry,
            AppointmentService appointmentService,
            QueueTokenService queueTokenService,
            PlatformTransactionManager transactionManager) {

        this.paymentRepository = paymentRepository;
        this.appointmentRepository = appointmentRepository;
        this.gatewayRepository = gatewayRepository;
        this.financePaymentRepository = financePaymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.providerRegistry = providerRegistry;
        this.appointmentService = appointmentService;
        this.queueTokenService = queueTokenService;

        this.transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

    // ==========================================
    // CREATE PAYMENT ORDER
    // ==========================================

    public PaymentGatewayProvider.GatewayOrderResponse createPaymentOrder(
            Long appointmentId,
            Long patientId,
            Long gatewayId) {

        PaymentOrderContext context = transactionTemplate.execute(status -> {

            Appointment appointment = appointmentRepository
                    .findByIdAndPatientIdForUpdate(
                            appointmentId,
                            patientId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Appointment not found for this patient."));

            if (!"PENDING_PAYMENT".equalsIgnoreCase(
                    appointment.getStatus())) {
                throw new IllegalStateException(
                        "Appointment is not awaiting payment.");
            }

            LocalDateTime now = LocalDateTime.now();

            if (appointment.getPaymentExpiresAt() == null
                    || !appointment.getPaymentExpiresAt().isAfter(now)) {
                throw new IllegalStateException(
                        "Appointment payment reservation has expired.");
            }

            Hospital hospital = appointment.getDepartment().getHospital();

            if (!hospital.isOnlineBookingEnabled()) {
                throw new IllegalStateException(
                        "Online appointment booking is disabled.");
            }

            BigDecimal bookingFee = hospital.getAppointmentBookingFee();

            if (bookingFee == null
                    || bookingFee.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException(
                        "Hospital booking fee is not configured.");
            }

            HospitalPaymentGateway gateway = gatewayRepository
                    .findByIdAndHospitalIdForUpdate(
                            gatewayId,
                            hospital.getId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment gateway not found for this hospital."));

            validateGatewayEnabled(gateway);

            boolean existingPendingPayment = paymentRepository
                    .findByAppointmentIdOrderByCreatedAtDesc(appointmentId)
                    .stream()
                    .anyMatch(existing ->
                            ("PENDING".equalsIgnoreCase(
                                    existing.getPaymentStatus())
                                    || "INITIATED".equalsIgnoreCase(
                                    existing.getPaymentStatus()))
                                    && existing.getExpiresAt() != null
                                    && existing.getExpiresAt().isAfter(now));

            if (existingPendingPayment) {
                throw new IllegalStateException(
                        "A payment order already exists for this appointment.");
            }

            AppointmentPayment payment = new AppointmentPayment();

            payment.setAppointment(appointment);
            payment.setHospital(hospital);
            payment.setPatient(appointment.getPatient());
            payment.setAmount(bookingFee);
            payment.setCurrency("INR");
            payment.setGatewayProvider(gateway.getProvider());
            payment.setPaymentStatus("INITIATED");
            payment.setExpiresAt(appointment.getPaymentExpiresAt());

            paymentRepository.saveAndFlush(payment);

            return new PaymentOrderContext(
                    payment.getId(),
                    gateway.getId(),
                    hospital.getId(),
                    gateway.getProvider()
            );
        });

        if (context == null) {
            throw new IllegalStateException(
                    "Unable to initialize payment order.");
        }

        /*
         * The gateway API call happens after the database transaction.
         */

        AppointmentPayment payment = paymentRepository
                .findByIdForUpdate(context.paymentId())
                .orElseThrow(() -> new IllegalStateException(
                        "Appointment payment not found."));

        HospitalPaymentGateway gateway = getGateway(
                context.gatewayId(),
                context.hospitalId());

        PaymentGatewayProvider provider =
                providerRegistry.getProvider(context.provider());

        PaymentGatewayProvider.GatewayOrderResponse order;

        try {
            order = provider.createOrder(gateway, payment);

        } catch (Exception exception) {

            markPaymentPending(
                    context.paymentId(),
                    "Gateway order creation result is uncertain. Reconciliation is required.");

            throw new IllegalStateException(
                    "Unable to confirm payment order creation. "
                            + "Do not create another order until reconciliation.",
                    exception);
        }

        if (order == null
                || isBlank(order.gatewayOrderId())) {

            markPaymentPending(
                    context.paymentId(),
                    "Gateway did not return a confirmed order ID.");

            throw new IllegalStateException(
                    "Gateway order creation could not be confirmed.");
        }

        transactionTemplate.executeWithoutResult(status -> {

            AppointmentPayment lockedPayment = paymentRepository
                    .findByIdForUpdate(context.paymentId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Appointment payment not found."));

            if (lockedPayment.getGatewayOrderId() != null
                    && !lockedPayment.getGatewayOrderId().equals(
                    order.gatewayOrderId())) {

                throw new IllegalStateException(
                        "A different gateway order is already associated with this payment.");
            }

            lockedPayment.setGatewayOrderId(order.gatewayOrderId());
            lockedPayment.setPaymentStatus("PENDING");
            lockedPayment.setFailureReason(null);

            paymentRepository.save(lockedPayment);
        });

        return order;
    }

    // ==========================================
    // VERIFY PATIENT CHECKOUT PAYMENT
    // ==========================================

    public AppointmentPayment verifyPayment(
            Long paymentId,
            Long patientId,
            Map<String, String> paymentData) {

        if (paymentData == null || paymentData.isEmpty()) {
            throw new IllegalArgumentException(
                    "Payment verification data is missing.");
        }

        PaymentVerificationContext context =
                transactionTemplate.execute(status -> {

                    AppointmentPayment payment = paymentRepository
                            .findByIdForUpdate(paymentId)
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Payment not found."));

                    if (!payment.getPatient().getId().equals(patientId)) {
                        throw new SecurityException(
                                "You are not authorized to verify this payment.");
                    }

                    if ("SUCCESS".equalsIgnoreCase(
                            payment.getPaymentStatus())) {
                        return null;
                    }

                    if (!"PENDING".equalsIgnoreCase(
                            payment.getPaymentStatus())
                            && !"INITIATED".equalsIgnoreCase(
                            payment.getPaymentStatus())) {
                        throw new IllegalStateException(
                                "Payment cannot be verified in its current state.");
                    }

                    HospitalPaymentGateway gateway =
                            getVerifiedGateway(payment);

                    return new PaymentVerificationContext(
                            payment.getId(),
                            payment.getGatewayOrderId(),
                            payment.getGatewayProvider(),
                            gateway.getId(),
                            payment.getHospital().getId()
                    );
                });

        if (context == null) {
            return paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment not found."));
        }

        String receivedOrderId =
                paymentData.get("razorpay_order_id");

        String receivedPaymentId =
                paymentData.get("razorpay_payment_id");

        if (isBlank(receivedOrderId)
                || isBlank(receivedPaymentId)
                || !receivedOrderId.equals(context.gatewayOrderId())) {

            throw new IllegalArgumentException(
                    "Invalid payment order information.");
        }

        HospitalPaymentGateway gateway = getGateway(
                context.gatewayId(),
                context.hospitalId());

        PaymentGatewayProvider provider =
                providerRegistry.getProvider(context.provider());

        if (!provider.verifyPaymentSignature(gateway, paymentData)) {
            throw new SecurityException(
                    "Payment signature verification failed.");
        }

        PaymentGatewayProvider.GatewayPaymentDetails details =
                provider.fetchPaymentDetails(
                        gateway,
                        context.gatewayOrderId(),
                        receivedPaymentId);

        return transactionTemplate.execute(status -> {

            AppointmentPayment payment = paymentRepository
                    .findByIdForUpdate(context.paymentId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment not found."));

            if ("SUCCESS".equalsIgnoreCase(
                    payment.getPaymentStatus())) {
                return payment;
            }

            validateGatewayDetails(
                    payment,
                    details,
                    receivedPaymentId);

            return processVerifiedGatewayDetails(payment, details);
        });
    }

    // ==========================================
    // PROCESS RAZORPAY WEBHOOK
    // ==========================================

    public AppointmentPayment processRazorpayWebhook(
            String payload,
            String signature,
            String eventId) {

        if (isBlank(payload)
                || isBlank(signature)
                || isBlank(eventId)) {

            throw new IllegalArgumentException(
                    "Webhook payload, signature, and event ID are required.");
        }

        JSONObject root;

        try {
            root = new JSONObject(payload);

        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Invalid Razorpay webhook JSON payload.");
        }

        String eventType = root.optString("event", "");

        if (!eventType.startsWith("payment.")) {
            throw new IllegalArgumentException(
                    "Unsupported Razorpay webhook event.");
        }

        JSONObject paymentEntity;

        try {
            paymentEntity = root
                    .getJSONObject("payload")
                    .getJSONObject("payment")
                    .getJSONObject("entity");

        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Payment information is missing from webhook.");
        }

        String receivedOrderId =
                paymentEntity.optString("order_id", "");

        String receivedPaymentId =
                paymentEntity.optString("id", "");

        if (isBlank(receivedOrderId)
                || isBlank(receivedPaymentId)) {

            throw new IllegalArgumentException(
                    "Webhook does not contain valid payment identifiers.");
        }

        /*
         * Use the order ID only as a lookup hint.
         * It is not proof of successful payment.
         */

        PaymentVerificationContext context =
                transactionTemplate.execute(status -> {

                    AppointmentPayment payment = paymentRepository
                            .findByGatewayOrderId(receivedOrderId)
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "No SmartOPD payment matches this Razorpay order."));

                    HospitalPaymentGateway gateway =
                            getVerifiedGateway(payment);

                    if (!"RAZORPAY".equalsIgnoreCase(
                            gateway.getProvider())) {
                        throw new SecurityException(
                                "Webhook does not match a Razorpay gateway.");
                    }

                    return new PaymentVerificationContext(
                            payment.getId(),
                            payment.getGatewayOrderId(),
                            payment.getGatewayProvider(),
                            gateway.getId(),
                            payment.getHospital().getId()
                    );
                });

        HospitalPaymentGateway gateway = getGateway(
                context.gatewayId(),
                context.hospitalId());

        PaymentGatewayProvider provider =
                providerRegistry.getProvider(context.provider());

        /*
         * Verify the exact raw webhook body before trusting its contents.
         */

        if (!provider.verifyWebhookSignature(
                gateway,
                payload,
                signature)) {

            throw new SecurityException(
                    "Razorpay webhook signature verification failed.");
        }

        /*
         * Claim the webhook event using its unique provider/event ID.
         */

        Boolean eventAlreadyProcessed =
                transactionTemplate.execute(status -> {

                    PaymentWebhookEvent event =
                            webhookEventRepository
                                    .findByProviderAndEventIdForUpdate(
                                            "RAZORPAY",
                                            eventId)
                                    .orElse(null);

                    if (event != null) {
                        return "PROCESSED".equalsIgnoreCase(
                                event.getStatus());
                    }

                    event = new PaymentWebhookEvent();

                    event.setGatewayProvider("RAZORPAY");
                    event.setGatewayEventId(eventId);
                    event.setEventType(eventType);
                    event.setStatus("PROCESSING");

                    AppointmentPayment payment =
                            paymentRepository.findById(
                                            context.paymentId())
                                    .orElseThrow(() ->
                                            new IllegalArgumentException(
                                                    "Payment not found."));

                    event.setAppointmentPayment(payment);

                    try {
                        webhookEventRepository.saveAndFlush(event);
                        return false;

                    } catch (DataIntegrityViolationException exception) {

                        /*
                         * Another request may have inserted the same event.
                         * The unique database constraint is authoritative.
                         */
                        throw new IllegalStateException(
                                "Duplicate webhook event is being processed.");
                    }
                });

        if (Boolean.TRUE.equals(eventAlreadyProcessed)) {
            return paymentRepository.findById(context.paymentId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment not found."));
        }

        /*
         * Fetch authoritative payment details outside the DB transaction.
         */

        PaymentGatewayProvider.GatewayPaymentDetails details;

        try {
            details = provider.fetchPaymentDetails(
                    gateway,
                    receivedOrderId,
                    receivedPaymentId);

        } catch (Exception exception) {

            markWebhookFailed(
                    eventId,
                    "Unable to retrieve authoritative Razorpay payment details.");

            throw new IllegalStateException(
                    "Payment status could not be verified. Webhook can be retried.",
                    exception);
        }

        try {

            return transactionTemplate.execute(status -> {

                PaymentWebhookEvent event =
                        webhookEventRepository
                                .findByProviderAndEventIdForUpdate(
                                        "RAZORPAY",
                                        eventId)
                                .orElseThrow(() ->
                                        new IllegalStateException(
                                                "Webhook event record not found."));

                AppointmentPayment payment = paymentRepository
                        .findByIdForUpdate(context.paymentId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Payment not found."));

                if ("PROCESSED".equalsIgnoreCase(event.getStatus())) {
                    return payment;
                }

                validateGatewayDetails(
                        payment,
                        details,
                        receivedPaymentId);

                AppointmentPayment result =
                        processVerifiedGatewayDetails(payment, details);

                event.setStatus("PROCESSED");
                event.setProcessedAt(LocalDateTime.now());
                event.setFailureReason(null);

                webhookEventRepository.save(event);

                return result;
            });

        } catch (Exception exception) {

            markWebhookFailed(
                    eventId,
                    "Webhook processing failed. Retry or reconcile the payment.");

            throw exception;
        }
    }

    // ==========================================
    // PROCESS VERIFIED PAYMENT STATUS
    // ==========================================

    private AppointmentPayment processVerifiedGatewayDetails(
            AppointmentPayment payment,
            PaymentGatewayProvider.GatewayPaymentDetails details) {

        /*
         * Idempotency protection:
         * once a payment is successful, a repeated checkout callback or
         * webhook must not create another invoice, finance payment or token.
         *
         * A captured payment whose appointment expired is also SUCCESS;
         * its refund is handled by the separate refund-reconciliation flow.
         */
        if ("SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {
            return payment;
        }

        if (details.status()
                != PaymentGatewayProvider.GatewayPaymentStatus.SUCCESS) {

            if (details.status()
                    == PaymentGatewayProvider.GatewayPaymentStatus.FAILED
                    || details.status()
                    == PaymentGatewayProvider.GatewayPaymentStatus.CANCELLED
                    || details.status()
                    == PaymentGatewayProvider.GatewayPaymentStatus.EXPIRED) {

                payment.setPaymentStatus("FAILED");
                payment.setFailureReason(
                        "Gateway confirmed that payment was not captured.");

            } else {

                payment.setPaymentStatus("PENDING");
                payment.setFailureReason(
                        "Gateway payment status is not yet confirmed.");
            }

            return paymentRepository.save(payment);
        }

        /*
         * Successful capture confirmed by the gateway.
         */
        payment.setGatewayPaymentId(details.gatewayPaymentId());
        payment.setTransactionReference(details.gatewayPaymentId());
        payment.setPaymentStatus("SUCCESS");
        payment.setPaidAt(LocalDateTime.now());
        payment.setFailureReason(null);

        Appointment appointment =
                appointmentService.confirmAfterVerifiedPayment(
                        payment.getAppointment().getId());

        /*
         * Never confirm an expired appointment.
         * Captured payments in this situation require refund reconciliation.
         */
        if (!"CONFIRMED".equalsIgnoreCase(appointment.getStatus())) {

            payment.setFailureReason(
                    "Payment captured, but appointment was not confirmed. "
                            + "Refund reconciliation is required.");

            return paymentRepository.save(payment);
        }

        /*
         * Defensive duplicate check. The payment row is locked by the
         * caller's transaction; the database uniqueness constraint on the
         * finance transaction reference remains the final protection.
         */
        if (financePaymentRepository
                .existsByTransactionReferenceAndHospitalId(
                        details.gatewayPaymentId(),
                        payment.getHospital().getId())) {

            throw new IllegalStateException(
                    "Finance payment already exists for this transaction.");
        }

        // ==========================================
        // CREATE BOOKING FEE INVOICE
        // ==========================================

        PatientInvoice invoice = new PatientInvoice();

        invoice.setHospital(payment.getHospital());
        invoice.setDepartment(appointment.getDepartment());
        invoice.setPatient(payment.getPatient());
        invoice.setAppointment(appointment);

        invoice.setInvoiceNumber(
                "SOPD-" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 16)
                        .toUpperCase());

        invoice.setTotalAmount(payment.getAmount());
        invoice.setPaidAmount(payment.getAmount());
        invoice.setBalanceAmount(BigDecimal.ZERO);
        invoice.setPaymentStatus("PAID");
        invoice.setInvoiceStatus("OPEN");

        invoiceRepository.saveAndFlush(invoice);

        // ==========================================
        // CREATE BOOKING FEE INVOICE ITEM
        // ==========================================

        InvoiceItem item = new InvoiceItem();

        item.setInvoice(invoice);
        item.setDepartment(appointment.getDepartment());
        item.setServiceName("Appointment Booking Fee");
        item.setCategory("BOOKING_FEE");
        item.setAmount(payment.getAmount());
        item.setQuantity(1);
        item.setStatus("PAID");
        item.setDescription("Online appointment booking fee.");

        invoiceItemRepository.save(item);

        // ==========================================
        // CREATE FINANCE PAYMENT
        // ==========================================

        Payment financePayment = new Payment();

        financePayment.setHospital(payment.getHospital());
        financePayment.setInvoice(invoice);
        financePayment.setAmount(payment.getAmount());
        financePayment.setPaymentMethod("ONLINE");
        financePayment.setPaymentStatus("SUCCESS");
        financePayment.setTransactionReference(
                details.gatewayPaymentId());
        financePayment.setPaymentDate(LocalDateTime.now());
        financePayment.setRemarks(
                "Verified online appointment booking fee.");

        financePaymentRepository.save(financePayment);

        payment.setInvoice(invoice);
        paymentRepository.save(payment);

        // ==========================================
        // GENERATE QUEUE TOKEN
        // ==========================================

        queueTokenService.generateToken(
                payment.getPatient(),
                appointment.getDepartment().getId(),
                appointment);

        return payment;
    }

    // ==========================================
    // VALIDATE GATEWAY PAYMENT DETAILS
    // ==========================================

    private void validateGatewayDetails(
            AppointmentPayment payment,
            PaymentGatewayProvider.GatewayPaymentDetails details,
            String receivedPaymentId) {

        if (details == null
                || isBlank(details.gatewayOrderId())
                || isBlank(details.gatewayPaymentId())
                || !payment.getGatewayOrderId().equals(
                details.gatewayOrderId())
                || !receivedPaymentId.equals(
                details.gatewayPaymentId())) {

            throw new SecurityException(
                    "Gateway payment details do not match.");
        }

        if (details.amount() == null
                || details.amount().compareTo(payment.getAmount()) != 0
                || !"INR".equalsIgnoreCase(details.currency())
                || !"INR".equalsIgnoreCase(payment.getCurrency())) {

            throw new SecurityException(
                    "Payment amount or currency mismatch.");
        }
    }

    // ==========================================
    // GET VERIFIED GATEWAY
    // ==========================================

    private HospitalPaymentGateway getVerifiedGateway(
            AppointmentPayment payment) {

        HospitalPaymentGateway gateway = gatewayRepository
                .findByHospitalIdAndProvider(
                        payment.getHospital().getId(),
                        payment.getGatewayProvider())
                .orElseThrow(() -> new IllegalStateException(
                        "Payment gateway configuration not found."));

        validateGatewayEnabled(gateway);

        return gateway;
    }

    private HospitalPaymentGateway getGateway(
            Long gatewayId,
            Long hospitalId) {

        HospitalPaymentGateway gateway = gatewayRepository
                .findByIdAndHospitalId(gatewayId, hospitalId)
                .orElseThrow(() -> new IllegalStateException(
                        "Payment gateway configuration not found."));

        validateGatewayEnabled(gateway);

        return gateway;
    }

    private void validateGatewayEnabled(
            HospitalPaymentGateway gateway) {

        if (!gateway.isEnabled()
                || !"VERIFIED".equalsIgnoreCase(
                gateway.getVerificationStatus())) {

            throw new IllegalStateException(
                    "Payment gateway is not verified and enabled.");
        }
    }

    // ==========================================
    // WEBHOOK FAILURE HANDLING
    // ==========================================

    private void markWebhookFailed(
            String eventId,
            String reason) {

        transactionTemplate.executeWithoutResult(status -> {

            PaymentWebhookEvent event =
                    webhookEventRepository
                            .findByProviderAndEventIdForUpdate(
                                    "RAZORPAY",
                                    eventId)
                            .orElse(null);

            if (event != null
                    && !"PROCESSED".equalsIgnoreCase(
                    event.getStatus())) {

                event.setStatus("FAILED");
                event.setFailureReason(reason);

                webhookEventRepository.save(event);
            }
        });
    }

    private void markPaymentPending(
            Long paymentId,
            String reason) {

        transactionTemplate.executeWithoutResult(status -> {

            AppointmentPayment payment = paymentRepository
                    .findByIdForUpdate(paymentId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment not found."));

            if (!"SUCCESS".equalsIgnoreCase(
                    payment.getPaymentStatus())) {

                payment.setPaymentStatus("PENDING");
                payment.setFailureReason(reason);

                paymentRepository.save(payment);
            }
        });
    }

    // ==========================================
    // INTERNAL CONTEXT RECORDS
    // ==========================================

    private record PaymentOrderContext(
            Long paymentId,
            Long gatewayId,
            Long hospitalId,
            String provider) {
    }

    private record PaymentVerificationContext(
            Long paymentId,
            String gatewayOrderId,
            String provider,
            Long gatewayId,
            Long hospitalId) {
    }

    // ==========================================
    // UTILITY
    // ==========================================

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}