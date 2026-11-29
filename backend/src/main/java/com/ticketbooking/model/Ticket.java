package com.ticketbooking.model;

import com.ticketbooking.model.enums.TicketStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "tickets")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ticket_id")
    private Long id;

    @Column(name = "ticket_code", unique = true, nullable = false, length = 30)
    private String ticketCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_trip_seat_id", nullable = false)
    private TripSeat tripSeat;

    @Column(name = "ticket_passenger_name", nullable = false, length = 100)
    private String passengerName;

    @Column(name = "ticket_passenger_phone", length = 15)
    private String passengerPhone;

    @Column(name = "ticket_passenger_id_card", length = 20)
    private String passengerIdCard;

    @Column(name = "ticket_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_status", nullable = false, length = 10)
    private TicketStatus status = TicketStatus.ACTIVE;
}
