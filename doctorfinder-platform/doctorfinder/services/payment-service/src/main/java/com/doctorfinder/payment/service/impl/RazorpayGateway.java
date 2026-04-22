package com.doctorfinder.payment.service.impl;

import com.doctorfinder.payment.dto.request.CreateOrderRequest;
import com.doctorfinder.payment.dto.request.VerifyPaymentRequest;
import com.doctorfinder.payment.dto.response.OrderResponse;
import com.doctorfinder.payment.dto.response.RefundResponse;
import com.doctorfinder.payment.dto.response.VerificationResponse;
import com.doctorfinder.payment.exception.PaymentException;
import com.doctorfinder.payment.service.PaymentGateway;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Refund;
import com.razorpay.Utils;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * RazorpayGateway — Razorpay-specific payment gateway implementation.
 *
 * SOLID (SRP): Only handles Razorpay SDK calls.
 * SOLID (LSP): Fully substitutable for PaymentGateway interface.
 *
 * KEY SECURITY NOTE:
 * Payment verification uses HMAC-SHA256 over (orderId + "|" + paymentId)
 * with the Razorpay key secret. Never skip this step — it prevents replay attacks.
 */
@Service("razorpay")
@Slf4j
public class RazorpayGateway implements PaymentGateway {

    private final RazorpayClient razorpayClient;
    private final String keySecret;

    public RazorpayGateway(
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret) {
        this.keySecret = keySecret;
        try {
            this.razorpayClient = new RazorpayClient(keyId, keySecret);
        } catch (RazorpayException e) {
            throw new IllegalStateException("Failed to initialize Razorpay client", e);
        }
    }

    // ─── Create Order ─────────────────────────────────────────────────────────

    @Override
    public OrderResponse createOrder(CreateOrderRequest request) {
        try {
            JSONObject orderRequest = new JSONObject();
            // Razorpay uses paise (INR × 100)
            orderRequest.put("amount", request.amount().multiply(BigDecimal.valueOf(100)).intValue());
            orderRequest.put("currency", request.currency());
            orderRequest.put("receipt", "appt_" + request.appointmentId());
            orderRequest.put("notes", new JSONObject()
                    .put("appointment_id", request.appointmentId())
                    .put("patient_id", request.patientId())
                    .put("doctor_id", request.doctorId())
            );

            Order order = razorpayClient.orders.create(orderRequest);
            log.info("Razorpay order created: {} for appointment {}",
                    order.get("id"), request.appointmentId());

            return new OrderResponse(
                    order.get("id"),
                    request.amount(),
                    request.currency(),
                    order.get("status")
            );
        } catch (RazorpayException e) {
            log.error("Failed to create Razorpay order: {}", e.getMessage());
            throw new PaymentException("Payment order creation failed: " + e.getMessage());
        }
    }

    // ─── Verify Payment ───────────────────────────────────────────────────────

    /**
     * Verifies Razorpay payment using HMAC-SHA256 signature.
     *
     * Signature = HMAC_SHA256(razorpayOrderId + "|" + razorpayPaymentId, keySecret)
     * If signatures match, payment is authentic and captured.
     */
    @Override
    public VerificationResponse verifyPayment(VerifyPaymentRequest request) {
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id",   request.razorpayOrderId());
            attributes.put("razorpay_payment_id", request.razorpayPaymentId());
            attributes.put("razorpay_signature",  request.razorpaySignature());

            Utils.verifyPaymentSignature(attributes, keySecret);

            // Fetch payment details
            com.razorpay.Payment payment = razorpayClient.payments.fetch(request.razorpayPaymentId());
            String method = payment.get("method"); // card, upi, netbanking, wallet

            log.info("Payment verified: {} via {}", request.razorpayPaymentId(), method);
            return new VerificationResponse(true, request.razorpayPaymentId(), method, "Payment verified");

        } catch (RazorpayException e) {
            log.warn("Payment verification failed: {}", e.getMessage());
            return new VerificationResponse(false, null, null, "Signature mismatch — payment rejected");
        }
    }

    // ─── Refund ───────────────────────────────────────────────────────────────

    @Override
    public RefundResponse refund(String paymentId, BigDecimal amount, String reason) {
        try {
            JSONObject refundRequest = new JSONObject();
            refundRequest.put("amount", amount.multiply(BigDecimal.valueOf(100)).intValue());
            refundRequest.put("notes", new JSONObject().put("reason", reason));

            Refund refund = razorpayClient.payments.refund(paymentId, refundRequest);
            log.info("Refund initiated: {} for payment {}", refund.get("id"), paymentId);

            return new RefundResponse(
                    refund.get("id"),
                    amount,
                    refund.get("status")
            );
        } catch (RazorpayException e) {
            log.error("Refund failed for payment {}: {}", paymentId, e.getMessage());
            throw new PaymentException("Refund failed: " + e.getMessage());
        }
    }

    // ─── Status Check ─────────────────────────────────────────────────────────

    @Override
    public String getPaymentStatus(String paymentId) {
        try {
            com.razorpay.Payment payment = razorpayClient.payments.fetch(paymentId);
            return payment.get("status");
        } catch (RazorpayException e) {
            throw new PaymentException("Failed to fetch payment status: " + e.getMessage());
        }
    }
}
