package com.ticketbooking.model;

import com.ticketbooking.model.enums.TripStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "trips")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trip_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_route_id", nullable = false)
    private Route route;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Column(name = "trip_departure_time", nullable = false)
    private LocalDateTime departureTime;

    @Column(name = "trip_arrival_time", nullable = false)
    private LocalDateTime arrivalTime;

    @Column(name = "trip_base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "trip_status", nullable = false, length = 15)
    private TripStatus status = TripStatus.SCHEDULED;

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<TripSeat> tripSeats;

    @OneToMany(mappedBy = "trip", fetch = FetchType.LAZY)
    private List<Booking> bookings;
}
