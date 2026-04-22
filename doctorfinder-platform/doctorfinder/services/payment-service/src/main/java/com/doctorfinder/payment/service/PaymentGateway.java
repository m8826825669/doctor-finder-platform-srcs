package com.doctorfinder.payment.service;

import com.doctorfinder.payment.dto.request.CreateOrderRequest;
import com.doctorfinder.payment.dto.request.VerifyPaymentRequest;
import com.doctorfinder.payment.dto.response.OrderResponse;
import com.doctorfinder.payment.dto.response.RefundResponse;
import com.doctorfinder.payment.dto.response.VerificationResponse;

import java.math.BigDecimal;

/**
 * PaymentGateway — abstraction over any payment provider.
 *
 * SOLID (OCP): Add Stripe, PayU, Paytm without touching PaymentService.
 * SOLID (DIP): PaymentService depends on this interface, not Razorpay directly.
 *
 * Current implementation: RazorpayGateway
 * Future: StripeGateway, PayUGateway
 */
public interface PaymentGateway {

    /**
     * Creates a payment order with the gateway.
     * Returns an order ID the frontend uses to open the checkout widget.
     */
    OrderResponse createOrder(CreateOrderRequest request);

    /**
     * Verifies the payment signature after user completes checkout.
     * Returns success/failure with captured transaction details.
     */
    VerificationResponse verifyPayment(VerifyPaymentRequest request);

    /**
     * Initiates a full or partial refund.
     */
    RefundResponse refund(String paymentId, BigDecimal amount, String reason);

    /**
     * Fetches current payment status from the gateway (for reconciliation).
     */
    String getPaymentStatus(String paymentId);
}
