package com.ticketbooking.repository;

import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByIdempotencyKey(String idempotencyKey);

    List<PaymentTransaction> findByBookingId(Long bookingId);

    List<PaymentTransaction> findByStatus(PaymentStatus status);
}
