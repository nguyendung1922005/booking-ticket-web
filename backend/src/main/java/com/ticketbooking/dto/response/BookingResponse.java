package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {

    private Long id;
    private String bookingReference;
    private Long userId;
    private String userName;
    private Long tripId;
    private String tripNumber;
    private String origin;
    private String destination;
    private LocalDateTime departureTime;
    private LocalDateTime bookingDate;
    private BookingStatus status;
    private BigDecimal totalAmount;
    private List<TicketResponse> tickets;
    private String paymentStatus;
}
