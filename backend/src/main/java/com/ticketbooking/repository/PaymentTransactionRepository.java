package com.ticketbooking.repository;

import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentTransaction> findByTransactionRef(String transactionRef);

    Optional<PaymentTransaction> findFirstByBookingIdAndStatusOrderByPaidAtDesc(Long bookingId, PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT p FROM PaymentTransaction p JOIN FETCH p.booking WHERE p.idempotencyKey = :idempotencyKey")
    Optional<PaymentTransaction> findByIdempotencyKeyForUpdate(@Param("idempotencyKey") String idempotencyKey);

    List<PaymentTransaction> findByBookingId(Long bookingId);

    List<PaymentTransaction> findByStatus(PaymentStatus status);

    @Query("""
        SELECT p FROM PaymentTransaction p
        JOIN FETCH p.booking b
        JOIN FETCH b.user
        JOIN FETCH b.trip t
        JOIN FETCH t.route
        JOIN FETCH t.vehicle
        ORDER BY p.createdAt DESC
    """)
    List<PaymentTransaction> findAllWithDetailsOrderByCreatedAtDesc();

    @Query("""
        SELECT p FROM PaymentTransaction p
        JOIN FETCH p.booking b
        JOIN FETCH b.user
        JOIN FETCH b.trip t
        JOIN FETCH t.route
        JOIN FETCH t.vehicle
        WHERE p.createdAt BETWEEN :from AND :to
        ORDER BY p.createdAt DESC
    """)
    List<PaymentTransaction> findByDateRangeWithDetailsOrderByCreatedAtDesc(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );
}
