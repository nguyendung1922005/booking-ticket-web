package com.ticketbooking.dto.request;

import lombok.Data;
import java.util.List;

@Data
public class BookingRequest {
    private Long tripId;
    private List<Long> tripSeatIds;         // IDs từ bảng trip_seats
    private List<PassengerInfo> passengers; // Thông tin từng hành khách

    @Data
    public static class PassengerInfo {
        private Long tripSeatId;
        private String passengerName;
        private String passengerPhone;
        private String passengerIdCard;
    }
}
