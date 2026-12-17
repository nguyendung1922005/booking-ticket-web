package com.ticketbooking.repository;

import com.ticketbooking.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByBookingId(Long bookingId);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.booking b
        JOIN FETCH b.trip tr
        JOIN FETCH tr.route
        JOIN FETCH tr.vehicle
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE t.booking.id = :bookingId
        ORDER BY t.id ASC
    """)
    List<Ticket> findByBookingIdWithTripSeat(@Param("bookingId") Long bookingId);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.booking b
        JOIN FETCH b.user
        JOIN FETCH b.trip tr
        JOIN FETCH tr.route
        JOIN FETCH tr.vehicle
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE t.id = :id
    """)
    Optional<Ticket> findByIdWithDetails(@Param("id") Long id);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.booking b
        JOIN FETCH b.user
        JOIN FETCH b.trip tr
        JOIN FETCH tr.route
        JOIN FETCH tr.vehicle
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE UPPER(t.ticketCode) = UPPER(:ticketCode)
    """)
    Optional<Ticket> findByTicketCodeWithDetails(@Param("ticketCode") String ticketCode);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.booking b
        JOIN FETCH b.trip tr
        JOIN FETCH tr.route
        JOIN FETCH tr.vehicle
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE b.user.id = :userId
        ORDER BY b.createdAt DESC, t.id ASC
    """)
    List<Ticket> findByUserIdWithDetails(@Param("userId") Long userId);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.booking b
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE t.tripSeat.id IN :tripSeatIds
          AND t.status = com.ticketbooking.model.enums.TicketStatus.ACTIVE
    """)
    List<Ticket> findActiveByTripSeatIdsWithDetails(@Param("tripSeatIds") List<Long> tripSeatIds);

    @Query("""
        SELECT DISTINCT t.booking.id FROM Ticket t
        WHERE t.tripSeat.id IN :tripSeatIds
          AND t.status = com.ticketbooking.model.enums.TicketStatus.ACTIVE
    """)
    List<Long> findActiveBookingIdsByTripSeatIds(@Param("tripSeatIds") List<Long> tripSeatIds);

    @Query("""
        SELECT DISTINCT t.tripSeat.id FROM Ticket t
        WHERE t.tripSeat.id IN :tripSeatIds
          AND t.status = com.ticketbooking.model.enums.TicketStatus.ACTIVE
    """)
    List<Long> findTripSeatIdsWithActiveTicket(@Param("tripSeatIds") List<Long> tripSeatIds);

    @Query("""
        SELECT COUNT(t) FROM Ticket t
        WHERE t.status = com.ticketbooking.model.enums.TicketStatus.ACTIVE
          AND t.booking.status = com.ticketbooking.model.enums.BookingStatus.PAID
          AND t.booking.createdAt BETWEEN :from AND :to
    """)
    Long countActiveTicketsByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
        SELECT COUNT(t) FROM Ticket t
        WHERE t.status = com.ticketbooking.model.enums.TicketStatus.CANCELLED
          AND t.booking.createdAt BETWEEN :from AND :to
    """)
    Long countCancelledTicketsByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
