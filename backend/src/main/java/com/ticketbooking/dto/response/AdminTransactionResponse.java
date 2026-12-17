package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.VehicleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminTransactionResponse {
    private Long paymentId;
    private Long bookingId;
    private String bookingCode;
    private String transactionRef;
    private String userFullName;
    private String userEmail;
    private String origin;
    private String destination;
    private VehicleType vehicleType;
    private String vehicleCode;
    private LocalDateTime departureTime;
    private BigDecimal amount;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private BookingStatus bookingStatus;
    private long activeTicketCount;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}
