package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class BookingStatusResponse {
    private Long bookingId;
    private String bookingCode;
    private BookingStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime expiresAt;
    private LocalDateTime serverTime;
    private String note;
    private String transactionRef;
    private LocalDateTime paidAt;
}
