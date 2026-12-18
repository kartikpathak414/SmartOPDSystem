
package com.smartopd.system.service.payment;

import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.Refund;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;

import com.smartopd.system.model.AppointmentPayment;
import com.smartopd.system.model.HospitalPaymentGateway;

import org.json.JSONObject;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Component
public class RazorpayPaymentGatewayProvider
        implements PaymentGatewayProvider {

    private static final String PROVIDER_NAME = "RAZORPAY";

    private final HospitalPaymentGatewayCredentialService credentialService;

    public RazorpayPaymentGatewayProvider(
            HospitalPaymentGatewayCredentialService credentialService) {
        this.credentialService = credentialService;
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    // ==========================================
    // CREATE RAZORPAY ORDER
    // ==========================================

    @Override
    public GatewayOrderResponse createOrder(
            HospitalPaymentGateway gateway,
            AppointmentPayment payment) {

        validateGateway(gateway);

        if (payment == null || payment.getAmount() == null) {
            throw new IllegalArgumentException(
                    "Appointment payment and amount are required."
            );
        }

        if (!"INR".equalsIgnoreCase(payment.getCurrency())) {
            throw new IllegalArgumentException(
                    "Razorpay integration currently supports INR only."
            );
        }

        try {
            var credentials = getCredentials(gateway);

            RazorpayClient client = new RazorpayClient(
                    credentials.apiKey(),
                    credentials.apiSecret()
            );

            BigDecimal amount = payment.getAmount()
                    .setScale(2, RoundingMode.UNNECESSARY);

            long amountInPaise = amount
                    .movePointRight(2)
                    .longValueExact();

            if (amountInPaise <= 0) {
                throw new IllegalArgumentException(
                        "Payment amount must be greater than zero."
                );
            }

            JSONObject request = new JSONObject();

            request.put("amount", amountInPaise);
            request.put("currency", payment.getCurrency().toUpperCase());
            request.put("receipt", "SOPD" + payment.getId());

            JSONObject notes = new JSONObject();

            notes.put(
                    "smartopd_payment_id",
                    payment.getId().toString()
            );

            notes.put(
                    "smartopd_appointment_id",
                    payment.getAppointment().getId().toString()
            );

            notes.put(
                    "smartopd_hospital_id",
                    payment.getHospital().getId().toString()
            );

            request.put("notes", notes);

            Order order = client.orders.create(request);

            String orderId = order.get("id").toString();

            Map<String, String> metadata = new HashMap<>();

            metadata.put("razorpay_key_id", credentials.apiKey());
            metadata.put("razorpay_order_id", orderId);
            metadata.put("razorpay_amount", String.valueOf(amountInPaise));

            return new GatewayOrderResponse(
                    orderId,
                    null,
                    payment.getCurrency().toUpperCase(),
                    amount,
                    Map.copyOf(metadata)
            );

        } catch (RazorpayException exception) {
            throw new IllegalStateException(
                    "Unable to create Razorpay payment order.",
                    exception
            );
        }
    }

    // ==========================================
    // VERIFY CHECKOUT SIGNATURE
    // ==========================================

    @Override
    public boolean verifyPaymentSignature(
            HospitalPaymentGateway gateway,
            Map<String, String> paymentData) {

        if (gateway == null || paymentData == null) {
            return false;
        }

        String orderId = paymentData.get("razorpay_order_id");
        String paymentId = paymentData.get("razorpay_payment_id");
        String signature = paymentData.get("razorpay_signature");

        if (isBlank(orderId)
                || isBlank(paymentId)
                || isBlank(signature)) {
            return false;
        }

        try {
            var credentials = getCredentials(gateway);

            JSONObject attributes = new JSONObject();

            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);

            return Utils.verifyPaymentSignature(
                    attributes,
                    credentials.apiSecret()
            );

        } catch (Exception exception) {
            return false;
        }
    }

    // ==========================================
    // FETCH AUTHORITATIVE PAYMENT DETAILS
    // ==========================================

    @Override
    public GatewayPaymentDetails fetchPaymentDetails(
            HospitalPaymentGateway gateway,
            String gatewayOrderId,
            String gatewayPaymentId) {

        if (gateway == null
                || isBlank(gatewayOrderId)
                || isBlank(gatewayPaymentId)) {

            return unknownPayment(
                    gatewayOrderId,
                    gatewayPaymentId
            );
        }

        try {
            var credentials = getCredentials(gateway);

            RazorpayClient client = new RazorpayClient(
                    credentials.apiKey(),
                    credentials.apiSecret()
            );

            Order order = client.orders.fetch(gatewayOrderId);

            Payment payment = client.payments.fetch(gatewayPaymentId);

            String actualOrderId = payment.get("order_id").toString();

            if (!gatewayOrderId.equals(actualOrderId)) {
                return unknownPayment(
                        gatewayOrderId,
                        gatewayPaymentId
                );
            }

            long orderAmount =
                    ((Number) order.get("amount")).longValue();

            long paymentAmount =
                    ((Number) payment.get("amount")).longValue();

            String orderCurrency =
                    order.get("currency").toString();

            String paymentCurrency =
                    payment.get("currency").toString();

            if (orderAmount != paymentAmount
                    || !orderCurrency.equalsIgnoreCase(paymentCurrency)) {

                return unknownPayment(
                        gatewayOrderId,
                        gatewayPaymentId
                );
            }

            String paymentStatus =
                    payment.get("status").toString();

            String orderStatus =
                    order.get("status").toString();

            GatewayPaymentStatus status;

            if ("captured".equalsIgnoreCase(paymentStatus)
                    && "paid".equalsIgnoreCase(orderStatus)) {

                status = GatewayPaymentStatus.SUCCESS;

            } else if ("authorized".equalsIgnoreCase(paymentStatus)
                    || "created".equalsIgnoreCase(paymentStatus)) {

                status = GatewayPaymentStatus.PENDING;

            } else if ("failed".equalsIgnoreCase(paymentStatus)) {

                status = GatewayPaymentStatus.FAILED;

            } else {

                // Unknown statuses must never confirm an appointment.
                status = GatewayPaymentStatus.UNKNOWN;
            }

            return new GatewayPaymentDetails(
                    actualOrderId,
                    gatewayPaymentId,
                    BigDecimal.valueOf(paymentAmount, 2),
                    paymentCurrency.toUpperCase(),
                    status
            );

        } catch (Exception exception) {

            return unknownPayment(
                    gatewayOrderId,
                    gatewayPaymentId
            );
        }
    }

    private GatewayPaymentDetails unknownPayment(
            String orderId,
            String paymentId) {

        return new GatewayPaymentDetails(
                orderId,
                paymentId,
                null,
                null,
                GatewayPaymentStatus.UNKNOWN
        );
    }

    // ==========================================
    // VERIFY RAZORPAY WEBHOOK SIGNATURE
    // ==========================================

    @Override
    public boolean verifyWebhookSignature(
            HospitalPaymentGateway gateway,
            String payload,
            String signature) {

        if (gateway == null
                || isBlank(payload)
                || isBlank(signature)) {

            return false;
        }

        try {
            var credentials = getCredentials(gateway);

            if (isBlank(credentials.webhookSecret())) {
                return false;
            }

            return Utils.verifyWebhookSignature(
                    payload,
                    signature,
                    credentials.webhookSecret()
            );

        } catch (Exception exception) {
            return false;
        }
    }

    // ==========================================
    // PROCESS REFUND
    // ==========================================

    @Override
    public GatewayRefundResponse refundPayment(
            HospitalPaymentGateway gateway,
            String gatewayPaymentId,
            BigDecimal amount,
            String receipt) {

        validateGateway(gateway);

        if (isBlank(gatewayPaymentId)) {
            throw new IllegalArgumentException(
                    "Razorpay payment ID is required for refund."
            );
        }

        if (amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0
                || amount.scale() > 2) {

            throw new IllegalArgumentException(
                    "A valid refund amount with at most two decimal places is required."
            );
        }

        try {
            var credentials = getCredentials(gateway);

            RazorpayClient client = new RazorpayClient(
                    credentials.apiKey(),
                    credentials.apiSecret()
            );

            Payment originalPayment =
                    client.payments.fetch(gatewayPaymentId);

            String paymentStatus =
                    originalPayment.get("status").toString();

            if (!"captured".equalsIgnoreCase(paymentStatus)) {
                throw new IllegalStateException(
                        "Only captured Razorpay payments can be refunded."
                );
            }

            String currency =
                    originalPayment.get("currency").toString();

            if (!"INR".equalsIgnoreCase(currency)) {
                throw new IllegalStateException(
                        "Only INR payments are supported for refunds."
                );
            }

            long capturedAmount =
                    ((Number) originalPayment.get("amount")).longValue();

            long alreadyRefunded =
                    ((Number) originalPayment.get("amount_refunded")).longValue();

            long remainingAmount =
                    capturedAmount - alreadyRefunded;

            long refundAmountInPaise = amount
                    .setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2)
                    .longValueExact();

            if (refundAmountInPaise <= 0
                    || refundAmountInPaise > remainingAmount) {

                throw new IllegalArgumentException(
                        "Refund amount exceeds the remaining refundable amount."
                );
            }

            JSONObject refundRequest = new JSONObject();

            refundRequest.put("amount", refundAmountInPaise);

            if (!isBlank(receipt)) {
                refundRequest.put("receipt", receipt);
            }

            JSONObject notes = new JSONObject();

            notes.put("source", "SMARTOPD");

            refundRequest.put("notes", notes);

            Refund refund = client.payments.refund(
                    gatewayPaymentId,
                    refundRequest
            );

            String refundId = refund.get("id").toString();

            String returnedPaymentId =
                    refund.get("payment_id").toString();

            if (!gatewayPaymentId.equals(returnedPaymentId)) {
                throw new IllegalStateException(
                        "Razorpay returned a refund for an unexpected payment."
                );
            }

            long returnedAmount =
                    ((Number) refund.get("amount")).longValue();

            String refundCurrency =
                    refund.get("currency").toString();

            String refundStatus =
                    refund.get("status").toString();

            return new GatewayRefundResponse(
                    refundId,
                    returnedPaymentId,
                    BigDecimal.valueOf(returnedAmount, 2),
                    refundCurrency,
                    refundStatus
            );

        } catch (RazorpayException exception) {
            throw new IllegalStateException(
                    "Unable to process Razorpay refund.",
                    exception
            );
        }
    }

    // ==========================================
    // CREDENTIAL ACCESS
    // ==========================================

    private HospitalPaymentGatewayCredentialService
            .DecryptedGatewayCredentials getCredentials(
            HospitalPaymentGateway gateway) {

        if (gateway == null
                || gateway.getId() == null
                || gateway.getHospital() == null
                || gateway.getHospital().getId() == null) {

            throw new IllegalStateException(
                    "Payment gateway is not properly associated with a hospital."
            );
        }

        return credentialService.getCredentials(
                gateway.getId(),
                gateway.getHospital().getId()
        );
    }

    // ==========================================
    // VALIDATION HELPERS
    // ==========================================

    private void validateGateway(HospitalPaymentGateway gateway) {

        if (gateway == null) {
            throw new IllegalArgumentException(
                    "Payment gateway is required."
            );
        }

        if (!PROVIDER_NAME.equalsIgnoreCase(gateway.getProvider())) {
            throw new IllegalArgumentException(
                    "This gateway is not a Razorpay gateway."
            );
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
