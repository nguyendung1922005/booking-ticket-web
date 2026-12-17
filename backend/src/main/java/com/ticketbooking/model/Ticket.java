package com.ticketbooking.model;

import com.ticketbooking.model.enums.TicketStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "tickets",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_tickets_active_trip_seat",
                columnNames = "ticket_active_trip_seat_guard")
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Ticket {

    /**
     * Cột sinh tự động = trip_seat_id khi vé ACTIVE, NULL khi vé đã hủy. Kèm UNIQUE constraint, DB đảm bảo
     * mỗi ghế của chuyến chỉ có tối đa MỘT vé ACTIVE — chốt chặn cuối cùng nếu khóa ở tầng ứng dụng bị bỏ sót.
     * Khớp với database/schema.sql; ứng dụng không bao giờ ghi cột này.
     */
    @Setter(AccessLevel.NONE)
    @Column(name = "ticket_active_trip_seat_guard", insertable = false, updatable = false,
            columnDefinition = "BIGINT GENERATED ALWAYS AS "
                    + "(CASE WHEN ticket_status = 'ACTIVE' THEN ticket_trip_seat_id ELSE NULL END)")
    private Long activeTripSeatGuard;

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
