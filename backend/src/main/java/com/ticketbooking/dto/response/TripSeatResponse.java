package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class TripSeatResponse {
    private Long id;          // trip_seat id
    private Long seatId;
    private String seatNumber;
    private SeatType seatType;
    private Integer rowIndex;
    private Integer colIndex;
    private BigDecimal extraPrice;
    private BigDecimal finalPrice;
    private TripSeatStatus status;
    private LocalDateTime lockedUntil;
    private Long remainingHoldSeconds;
    private boolean heldByCurrentUser;
    private String lockedByUserEmail;
}
