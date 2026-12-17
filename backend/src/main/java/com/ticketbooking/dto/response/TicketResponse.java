package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import lombok.*;
import java.math.BigDecimal;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class TicketResponse {
    private Long id;
    private String ticketCode;
    private Long bookingId;
    private String bookingCode;
    private BookingStatus bookingStatus;
    private Long tripId;
    private TripStatus tripStatus;
    private String seatNumber;
    private String seatType;
    private String passengerName;
    private String passengerPhone;
    private String passengerIdCard;
    private BigDecimal price;
    private TicketStatus status;
    private String origin;
    private String destination;
    private String departureTime;
    private String arrivalTime;
    private String vehicleName;
    private String vehicleCode;
    private VehicleType vehicleType;
}
