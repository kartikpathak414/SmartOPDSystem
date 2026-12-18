
package com.smartopd.system.controller;

import com.smartopd.system.service.payment.AppointmentPaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/webhooks/razorpay")
public class RazorpayWebhookController {

    private final AppointmentPaymentService appointmentPaymentService;

    public RazorpayWebhookController(
            AppointmentPaymentService appointmentPaymentService
    ) {
        this.appointmentPaymentService = appointmentPaymentService;
    }

    @PostMapping(consumes = "application/json")
    public ResponseEntity<String> handleRazorpayWebhook(
            @RequestBody String payload,
            @RequestHeader(
                    value = "X-Razorpay-Signature",
                    required = false
            ) String signature,
            @RequestHeader(
                    value = "X-Razorpay-Event-Id",
                    required = false
            ) String eventId
    ) {

        if (payload == null || payload.isBlank()
                || signature == null || signature.isBlank()
                || eventId == null || eventId.isBlank()) {

            return ResponseEntity
                    .badRequest()
                    .body("Missing required webhook information.");
        }

        try {

            appointmentPaymentService.processRazorpayWebhook(
                    payload,
                    signature,
                    eventId
            );

            return ResponseEntity.ok("Webhook received.");

        } catch (IllegalArgumentException exception) {

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Invalid webhook request.");

        } catch (Exception exception) {

            // Return 5xx so Razorpay can retry transient failures.
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Webhook processing failed.");
        }
    }
}
