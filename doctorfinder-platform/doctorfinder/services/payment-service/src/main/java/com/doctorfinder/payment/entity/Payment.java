package com.doctorfinder.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Payment — represents a payment transaction for an appointment.
 *
 * Razorpay Flow:
 *  1. Client calls POST /create-order → we create Razorpay order + store Payment(PENDING)
 *  2. Client completes payment on Razorpay checkout
 *  3. Client calls POST /verify with razorpay_payment_id, razorpay_order_id, razorpay_signature
 *  4. We verify HMAC signature → mark Payment(SUCCESS) → publish payment.success event
 */
@Entity
@Table(
    name = "payments",
    schema = "payment_schema",
    indexes = {
        @Index(name = "idx_payment_appointment", columnList = "appointment_id"),
        @Index(name = "idx_payment_order",       columnList = "razorpay_order_id"),
        @Index(name = "idx_payment_status",      columnList = "status")
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 30)
    private PaymentMethod paymentMethod;

    // Razorpay-specific fields
    @Column(name = "razorpay_order_id", unique = true, length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", unique = true, length = 100)
    private String razorpayPaymentId;

    @Column(name = "razorpay_signature", length = 255)
    private String razorpaySignature;

    // Refund fields
    @Column(name = "refund_id", length = 100)
    private String refundId;

    @Column(name = "refund_amount", precision = 10, scale = 2)
    private BigDecimal refundAmount;

    @Column(name = "refund_reason", length = 500)
    private String refundReason;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ─── Enums ────────────────────────────────────────────────────────────────

    public enum PaymentStatus {
        PENDING, SUCCESS, FAILED, REFUNDED, PARTIALLY_REFUNDED, REFUND_PENDING
    }

    public enum PaymentMethod {
        UPI, CARD, NET_BANKING, WALLET, EMI
    }

    // ─── Domain Methods ───────────────────────────────────────────────────────

    public boolean isRefundable() {
        return status == PaymentStatus.SUCCESS;
    }
}
