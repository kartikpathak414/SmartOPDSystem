
package com.smartopd.system.service.payment;

import com.smartopd.system.model.AppointmentPayment;
import com.smartopd.system.model.HospitalPaymentGateway;

import java.math.BigDecimal;
import java.util.Map;

public interface PaymentGatewayProvider {

    String getProviderName();

    GatewayOrderResponse createOrder(
            HospitalPaymentGateway gateway,
            AppointmentPayment payment
    );

    boolean verifyPaymentSignature(
            HospitalPaymentGateway gateway,
            Map<String, String> paymentData
    );

    GatewayPaymentDetails fetchPaymentDetails(
            HospitalPaymentGateway gateway,
            String gatewayOrderId,
            String gatewayPaymentId
    );

    boolean verifyWebhookSignature(
            HospitalPaymentGateway gateway,
            String payload,
            String signature
    );

    GatewayRefundResponse refundPayment(
            HospitalPaymentGateway gateway,
            String gatewayPaymentId,
            BigDecimal amount,
            String receipt
    );

    record GatewayOrderResponse(
            String gatewayOrderId,
            String checkoutUrl,
            String currency,
            BigDecimal amount,
            Map<String, String> metadata
    ) {}

    record GatewayPaymentDetails(
            String gatewayOrderId,
            String gatewayPaymentId,
            BigDecimal amount,
            String currency,
            GatewayPaymentStatus status
    ) {}

    record GatewayRefundResponse(
            String gatewayRefundId,
            String gatewayPaymentId,
            BigDecimal amount,
            String currency,
            String status
    ) {}

    enum GatewayPaymentStatus {
        CREATED,
        PENDING,
        SUCCESS,
        FAILED,
        CANCELLED,
        EXPIRED,
        UNKNOWN
    }
}
