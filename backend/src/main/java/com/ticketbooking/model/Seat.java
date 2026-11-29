package com.ticketbooking.model;

import com.ticketbooking.model.enums.SeatType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Entity
@Table(
        name = "seats",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_seats_vehicle_number", columnNames = {"seat_vehicle_id", "seat_number"}),
                @UniqueConstraint(name = "uk_seats_vehicle_grid", columnNames = {"seat_vehicle_id", "seat_row_index", "seat_col_index"})
        }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seat_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Column(name = "seat_number", nullable = false, length = 10)
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "seat_type", nullable = false, length = 10)
    private SeatType seatType;

    @Column(name = "seat_row_index", nullable = false)
    private Integer rowIndex;

    @Column(name = "seat_col_index", nullable = false)
    private Integer colIndex;

    @Builder.Default
    @Column(name = "seat_extra_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal extraPrice = BigDecimal.ZERO;

    @OneToMany(mappedBy = "seat", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<TripSeat> tripSeats;
}
