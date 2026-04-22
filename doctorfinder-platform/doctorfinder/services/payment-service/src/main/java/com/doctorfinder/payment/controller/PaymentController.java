package com.doctorfinder.payment.controller;

import com.doctorfinder.payment.dto.request.CreateOrderRequest;
import com.doctorfinder.payment.dto.request.RefundRequest;
import com.doctorfinder.payment.dto.request.VerifyPaymentRequest;
import com.doctorfinder.payment.dto.response.*;
import com.doctorfinder.payment.service.PaymentService;
import com.doctorfinder.payment.service.WebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * PaymentController — REST API for payment operations.
 * SOLID (SRP): HTTP handling only, no business logic.
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Razorpay payment processing")
public class PaymentController {

    private final PaymentService paymentService;
    private final WebhookService webhookService;

    @PostMapping("/create-order")
    @Operation(summary = "Create Razorpay payment order (PATIENT)")
    public ResponseEntity<ApiResponse<PaymentOrderResponse>> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader("X-User-Id") Long patientId) {
        return ResponseEntity.ok(ApiResponse.success("Order created",
                paymentService.createOrder(request, patientId)));
    }

    @PostMapping("/verify")
    @Operation(summary = "Verify payment signature after Razorpay checkout")
    public ResponseEntity<ApiResponse<PaymentVerifyResponse>> verify(
            @Valid @RequestBody VerifyPaymentRequest request,
            @RequestHeader("X-User-Id") Long patientId) {
        return ResponseEntity.ok(ApiResponse.success("Payment processed",
                paymentService.verifyAndCapture(request, patientId)));
    }

    @PostMapping("/{id}/refund")
    @Operation(summary = "Initiate refund (ADMIN only)")
    public ResponseEntity<ApiResponse<RefundInitiatedResponse>> refund(
            @PathVariable Long id,
            @Valid @RequestBody RefundRequest request,
            @RequestHeader("X-User-Role") String role) {
        if (!"ADMIN".equals(role)) {
            return ResponseEntity.status(403).body(ApiResponse.error("Admin access required"));
        }
        return ResponseEntity.ok(ApiResponse.success("Refund initiated",
                paymentService.initiateRefund(id, request)));
    }

    @GetMapping("/appointment/{appointmentId}")
    @Operation(summary = "Get payment for an appointment")
    public ResponseEntity<ApiResponse<PaymentDetailResponse>> getByAppointment(
            @PathVariable Long appointmentId) {
        return ResponseEntity.ok(ApiResponse.success("Payment found",
                paymentService.getByAppointmentId(appointmentId)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get payment by ID")
    public ResponseEntity<ApiResponse<PaymentDetailResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Payment found",
                paymentService.getById(id)));
    }

    /**
     * Razorpay Webhook — receives server-to-server payment events.
     * Used for async payment status updates (e.g., UPI payment confirmed after delay).
     * Signature verified via HMAC-SHA256 of raw body with webhook secret.
     */
    @PostMapping("/webhook/razorpay")
    @Operation(summary = "Razorpay webhook handler (internal)")
    public ResponseEntity<Void> razorpayWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Razorpay-Signature") String signature) {
        webhookService.handleRazorpayWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }
}
