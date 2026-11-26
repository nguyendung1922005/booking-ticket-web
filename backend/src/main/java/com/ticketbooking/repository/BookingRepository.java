package com.ticketbooking.repository;

import com.ticketbooking.model.Booking;
import com.ticketbooking.model.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    List<Booking> findByUserId(Long userId);

    List<Booking> findByStatus(BookingStatus status);

    @Query("SELECT b FROM Booking b WHERE b.trip.id = :tripId AND b.status = :status")
    List<Booking> findByTripIdAndStatus(@Param("tripId") Long tripId, @Param("status") BookingStatus status);

    // Thống kê doanh thu
    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Booking b " +
           "WHERE b.status = 'PAID' AND b.createdAt BETWEEN :from AND :to")
    java.math.BigDecimal sumRevenueByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.status = 'PAID' AND b.createdAt BETWEEN :from AND :to")
    Long countPaidBookings(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
