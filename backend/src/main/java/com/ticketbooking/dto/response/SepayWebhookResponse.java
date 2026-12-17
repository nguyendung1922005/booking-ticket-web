package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentStatus;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SepayWebhookResponse {
    private boolean success;
    private boolean duplicate;
    private boolean processed;
    private String bookingCode;
    private BookingStatus bookingStatus;
    private PaymentStatus paymentStatus;
    private String transactionRef;
    private String message;
}
