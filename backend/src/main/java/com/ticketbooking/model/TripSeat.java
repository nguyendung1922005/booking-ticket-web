package com.ticketbooking.model;

import com.ticketbooking.model.enums.TripSeatStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "trip_seats",
        uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "seat_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TripSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locked_by_user_id")
    private User lockedByUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TripSeatStatus status = TripSeatStatus.AVAILABLE;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "final_price", precision = 12, scale = 2)
    private BigDecimal finalPrice;

    @OneToMany(mappedBy = "tripSeat", fetch = FetchType.LAZY)
    private List<Ticket> tickets;
}
