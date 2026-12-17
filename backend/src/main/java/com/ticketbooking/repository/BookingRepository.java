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

    Optional<Booking> findByBookingCodeIgnoreCase(String bookingCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT b FROM Booking b WHERE UPPER(b.bookingCode) = UPPER(:bookingCode)")
    Optional<Booking> findByBookingCodeForUpdate(@Param("bookingCode") String bookingCode);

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

    boolean existsByTripId(Long tripId);

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.trip t
        JOIN FETCH t.route
        JOIN FETCH t.vehicle
        JOIN FETCH b.user
        ORDER BY b.createdAt DESC
    """)
    List<Booking> findAllWithDetailsOrderByCreatedAtDesc();

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.trip t
        JOIN FETCH t.route
        JOIN FETCH t.vehicle
        JOIN FETCH b.user
        WHERE b.status = :status
        ORDER BY b.createdAt DESC
    """)
    List<Booking> findByStatusWithDetailsOrderByCreatedAtDesc(@Param("status") BookingStatus status);

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.trip t
        JOIN FETCH t.route
        JOIN FETCH t.vehicle
        WHERE b.status = com.ticketbooking.model.enums.BookingStatus.PAID
          AND b.createdAt BETWEEN :from AND :to
        ORDER BY b.createdAt ASC
    """)
    List<Booking> findPaidBookingsInRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // Thống kê doanh thu
    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b " +
           "WHERE b.status = com.ticketbooking.model.enums.BookingStatus.PAID AND b.createdAt BETWEEN :from AND :to")
    java.math.BigDecimal sumRevenueByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.status = com.ticketbooking.model.enums.BookingStatus.PAID AND b.createdAt BETWEEN :from AND :to")
    Long countPaidBookings(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.status = :status AND b.createdAt BETWEEN :from AND :to")
    Long countByStatusAndDateRange(
            @Param("status") BookingStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );
}
