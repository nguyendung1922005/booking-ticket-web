package com.ticketbooking.repository;

import com.ticketbooking.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByBookingId(Long bookingId);

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.tripSeat ts
        JOIN FETCH ts.seat
        WHERE t.booking.id = :bookingId
    """)
    List<Ticket> findByBookingIdWithTripSeat(@Param("bookingId") Long bookingId);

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

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.status = 'ACTIVE' AND t.booking.createdAt BETWEEN :from AND :to")
    Long countActiveTicketsByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
