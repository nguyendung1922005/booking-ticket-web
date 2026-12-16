package com.ticketbooking.service;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.request.SepayWebhookRequest;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.dto.response.SepayConfigResponse;
import com.ticketbooking.dto.response.SepayWebhookResponse;

public interface PaymentService {
    PaymentTransactionResponse processPayment(Long userId, boolean isAdmin, PaymentRequest request);
    PaymentTransactionResponse getByIdempotencyKey(String key, Long userId, boolean isAdmin);
    SepayWebhookResponse handleSepayWebhook(String authorizationHeader, SepayWebhookRequest payload);
    SepayConfigResponse getSepayConfig();
}
