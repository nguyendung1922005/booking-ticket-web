package com.ticketbooking.repository;

import com.ticketbooking.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByBookingId(Long bookingId);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.status = 'ACTIVE' AND t.booking.createdAt BETWEEN :from AND :to")
    Long countActiveTicketsByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
