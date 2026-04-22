package com.doctorfinder.payment.service.impl;

import com.doctorfinder.payment.dto.request.CreateOrderRequest;
import com.doctorfinder.payment.dto.request.RefundRequest;
import com.doctorfinder.payment.dto.request.VerifyPaymentRequest;
import com.doctorfinder.payment.dto.response.*;
import com.doctorfinder.payment.entity.Payment;
import com.doctorfinder.payment.event.PaymentEvent;
import com.doctorfinder.payment.exception.PaymentException;
import com.doctorfinder.payment.exception.PaymentNotFoundException;
import com.doctorfinder.payment.repository.PaymentRepository;
import com.doctorfinder.payment.service.PaymentGateway;
import com.doctorfinder.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * PaymentServiceImpl — orchestrates the full payment lifecycle.
 *
 * SOLID (SRP): Orchestrates payment operations, delegates gateway calls to PaymentGateway.
 * SOLID (DIP): Depends on PaymentGateway abstraction, not RazorpayGateway directly.
 *
 * Saga Role: Listens to appointment.booked → creates pending payment record.
 *            On verify success → publishes payment.success.
 *            On verify failure → publishes payment.failed.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    // Inject by qualifier — easy to swap to StripeGateway later (OCP)
    @Qualifier("razorpay")
    private final PaymentGateway paymentGateway;

    // ─── Kafka: React to appointment booked ──────────────────────────────────

    @KafkaListener(topics = "appointment.booked", groupId = "payment-service-group")
    public void onAppointmentBooked(AppointmentBookedEvent event) {
        log.info("Appointment booked event received: {}", event.appointmentId());
        // Pre-create a PENDING payment record so we have a record even before user pays
        if (!paymentRepository.existsByAppointmentId(event.appointmentId())) {
            Payment payment = Payment.builder()
                    .appointmentId(event.appointmentId())
                    .patientId(event.patientId())
                    .doctorId(event.doctorId())
                    .amount(event.consultationFee())
                    .status(Payment.PaymentStatus.PENDING)
                    .build();
            paymentRepository.save(payment);
            log.info("Pending payment record created for appointment {}", event.appointmentId());
        }
    }

    // ─── Create Razorpay Order ────────────────────────────────────────────────

    @Override
    public PaymentOrderResponse createOrder(CreateOrderRequest request, Long patientId) {
        Payment payment = paymentRepository.findByAppointmentId(request.appointmentId())
                .orElseThrow(() -> new PaymentNotFoundException(
                        "No pending payment for appointment: " + request.appointmentId()));

        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new PaymentException("Payment already processed for this appointment");
        }

        OrderResponse order = paymentGateway.createOrder(request);
        payment.setRazorpayOrderId(order.orderId());
        paymentRepository.save(payment);

        log.info("Order created {} for appointment {}", order.orderId(), request.appointmentId());
        return new PaymentOrderResponse(
                payment.getId(), order.orderId(), order.amount(),
                order.currency(), request.appointmentId()
        );
    }

    // ─── Verify & Capture ────────────────────────────────────────────────────

    @Override
    public PaymentVerifyResponse verifyAndCapture(VerifyPaymentRequest request, Long patientId) {
        Payment payment = paymentRepository.findByRazorpayOrderId(request.razorpayOrderId())
                .orElseThrow(() -> new PaymentNotFoundException("Order not found: " + request.razorpayOrderId()));

        VerificationResponse verification = paymentGateway.verifyPayment(request);

        if (verification.success()) {
            payment.setStatus(Payment.PaymentStatus.SUCCESS);
            payment.setRazorpayPaymentId(request.razorpayPaymentId());
            payment.setRazorpaySignature(request.razorpaySignature());
            payment.setPaymentMethod(mapMethod(verification.method()));
            paymentRepository.save(payment);

            // Saga: notify appointment-service to confirm booking
            kafkaTemplate.send("payment.success", String.valueOf(payment.getAppointmentId()),
                    new PaymentEvent(payment.getId(), payment.getAppointmentId(),
                            "SUCCESS", LocalDateTime.now()));

            log.info("Payment success: {} for appointment {}",
                    request.razorpayPaymentId(), payment.getAppointmentId());
            return new PaymentVerifyResponse(true, payment.getId(), "Payment successful");

        } else {
            payment.setStatus(Payment.PaymentStatus.FAILED);
            payment.setFailureReason(verification.message());
            paymentRepository.save(payment);

            // Saga: notify appointment-service to cancel + release slot
            kafkaTemplate.send("payment.failed", String.valueOf(payment.getAppointmentId()),
                    new PaymentEvent(payment.getId(), payment.getAppointmentId(),
                            "FAILED", LocalDateTime.now()));

            log.warn("Payment failed for appointment {}", payment.getAppointmentId());
            return new PaymentVerifyResponse(false, payment.getId(), verification.message());
        }
    }

    // ─── Refund ───────────────────────────────────────────────────────────────

    @Override
    public RefundInitiatedResponse initiateRefund(Long paymentId, RefundRequest request) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + paymentId));

        if (!payment.isRefundable()) {
            throw new PaymentException("Payment is not eligible for refund. Status: " + payment.getStatus());
        }

        RefundResponse refund = paymentGateway.refund(
                payment.getRazorpayPaymentId(),
                request.amount() != null ? request.amount() : payment.getAmount(),
                request.reason()
        );

        payment.setStatus(Payment.PaymentStatus.REFUND_PENDING);
        payment.setRefundId(refund.refundId());
        payment.setRefundAmount(refund.amount());
        payment.setRefundReason(request.reason());
        payment.setRefundedAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // Notify patient
        kafkaTemplate.send("payment.refund.initiated", String.valueOf(payment.getAppointmentId()),
                new PaymentEvent(payment.getId(), payment.getAppointmentId(),
                        "REFUND_PENDING", LocalDateTime.now()));

        log.info("Refund initiated {} for payment {}", refund.refundId(), paymentId);
        return new RefundInitiatedResponse(refund.refundId(), refund.amount(), refund.status());
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public PaymentDetailResponse getByAppointmentId(Long appointmentId) {
        Payment payment = paymentRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new PaymentNotFoundException(
                        "Payment not found for appointment: " + appointmentId));
        return toDetailResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDetailResponse getById(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + paymentId));
        return toDetailResponse(payment);
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private Payment.PaymentMethod mapMethod(String razorpayMethod) {
        if (razorpayMethod == null) return null;
        return switch (razorpayMethod.toLowerCase()) {
            case "upi"         -> Payment.PaymentMethod.UPI;
            case "card"        -> Payment.PaymentMethod.CARD;
            case "netbanking"  -> Payment.PaymentMethod.NET_BANKING;
            case "wallet"      -> Payment.PaymentMethod.WALLET;
            case "emi"         -> Payment.PaymentMethod.EMI;
            default            -> null;
        };
    }

    private PaymentDetailResponse toDetailResponse(Payment p) {
        return new PaymentDetailResponse(
                p.getId(), p.getAppointmentId(), p.getPatientId(),
                p.getAmount(), p.getCurrency(), p.getStatus().name(),
                p.getPaymentMethod() != null ? p.getPaymentMethod().name() : null,
                p.getRazorpayOrderId(), p.getRazorpayPaymentId(),
                p.getRefundAmount(), p.getRefundedAt(), p.getCreatedAt()
        );
    }
}
