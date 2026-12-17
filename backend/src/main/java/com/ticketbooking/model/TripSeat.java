package com.ticketbooking.model;

import com.ticketbooking.model.enums.TripSeatStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(
        name = "trip_seats",
        uniqueConstraints = @UniqueConstraint(name = "uk_trip_seats_trip_seat", columnNames = {"trip_seat_trip_id", "trip_seat_seat_id"})
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TripSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trip_seat_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_seat_trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_seat_seat_id", nullable = false)
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_seat_locked_by_user_id")
    private User lockedByUser;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "trip_seat_status", nullable = false, length = 10)
    private TripSeatStatus status = TripSeatStatus.AVAILABLE;

    @Column(name = "trip_seat_locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "trip_seat_final_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal finalPrice;

    @OneToMany(mappedBy = "tripSeat", fetch = FetchType.LAZY)
    private List<Ticket> tickets;
}
