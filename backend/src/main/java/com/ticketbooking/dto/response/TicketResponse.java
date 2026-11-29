package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.TicketStatus;
import lombok.*;
import java.math.BigDecimal;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class TicketResponse {
    private Long id;
    private String ticketCode;
    private String bookingCode;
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
    private String vehicleName;
}
