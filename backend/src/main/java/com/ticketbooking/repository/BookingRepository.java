package com.ticketbooking.repository;

import com.ticketbooking.model.Booking;
import com.ticketbooking.model.enums.BookingStatus;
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

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    List<Booking> findByUserId(Long userId);

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Booking> findByStatus(BookingStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT b FROM Booking b WHERE b.status = com.ticketbooking.model.enums.BookingStatus.PENDING AND b.expiresAt < :now")
    List<Booking> findExpiredPendingBookings(@Param("now") LocalDateTime now);

    @Query("SELECT b.id FROM Booking b WHERE b.status = com.ticketbooking.model.enums.BookingStatus.PENDING AND b.expiresAt < :now")
    List<Long> findExpiredPendingBookingIds(@Param("now") LocalDateTime now);

    @Query("""
        SELECT b FROM Booking b
        WHERE b.user.id = :userId
          AND b.trip.id = :tripId
          AND b.status = com.ticketbooking.model.enums.BookingStatus.PENDING
          AND b.expiresAt >= :now
        ORDER BY b.createdAt DESC
    """)
    List<Booking> findActivePendingBookingsByUserAndTrip(
            @Param("userId") Long userId,
            @Param("tripId") Long tripId,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT b FROM Booking b WHERE b.trip.id = :tripId AND b.status = :status")
    List<Booking> findByTripIdAndStatus(@Param("tripId") Long tripId, @Param("status") BookingStatus status);

    // Thống kê doanh thu
    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b " +
           "WHERE b.status = 'PAID' AND b.createdAt BETWEEN :from AND :to")
    java.math.BigDecimal sumRevenueByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.status = 'PAID' AND b.createdAt BETWEEN :from AND :to")
    Long countPaidBookings(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
