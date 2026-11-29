package com.ticketbooking.model;

import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_transactions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_booking_id", nullable = false)
    private Booking booking;

    @Column(name = "payment_idempotency_key", unique = true, nullable = false, length = 64)
    private String idempotencyKey;

    @Column(name = "payment_transaction_ref", unique = true, length = 100)
    private String transactionRef;

    @Column(name = "payment_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 10)
    private PaymentMethod paymentMethod;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 10)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "payment_paid_at")
    private LocalDateTime paidAt;

    @CreationTimestamp
    @Column(name = "payment_created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
