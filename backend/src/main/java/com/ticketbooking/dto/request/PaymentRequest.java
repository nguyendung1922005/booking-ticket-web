package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.PaymentMethod;
import lombok.Data;

@Data
public class PaymentRequest {
    private Long bookingId;
    private PaymentMethod paymentMethod;
    private String idempotencyKey;  // Client tự sinh UUID để tránh double-submit
}
