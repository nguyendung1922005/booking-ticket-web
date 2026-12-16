package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class BookingResponse {
    private Long id;
    private String bookingCode;
    private Long tripId;
    private String origin;
    private String destination;
    private LocalDateTime departureTime;
    private BigDecimal totalAmount;
    private BookingStatus status;
    private String note;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<TicketResponse> tickets;
}
