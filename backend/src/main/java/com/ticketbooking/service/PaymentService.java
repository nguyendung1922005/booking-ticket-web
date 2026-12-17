package com.ticketbooking.service;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.response.PaymentTransactionResponse;

public interface PaymentService {
    PaymentTransactionResponse processPayment(Long userId, boolean isAdmin, PaymentRequest request);
    PaymentTransactionResponse getByIdempotencyKey(String key, Long userId, boolean isAdmin);
}
