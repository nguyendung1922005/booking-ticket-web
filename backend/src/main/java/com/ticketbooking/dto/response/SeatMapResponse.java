package com.ticketbooking.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SeatMapResponse {
    private TripResponse trip;
    private int rowCount;
    private int colCount;
    private int aisleAfterCol;
    private int maxSeatsPerBooking;
    private long availableCount;
    private long holdingCount;
    private long bookedCount;
    private long myHeldCount;
    private LocalDateTime myHoldExpiresAt;
    private Long pendingBookingId;
    private String pendingBookingCode;
    private LocalDateTime serverTime;
    private List<TripSeatResponse> seats;
}
