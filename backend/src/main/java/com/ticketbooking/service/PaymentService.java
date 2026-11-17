package com.ticketbooking.service;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.model.Payment;

public interface PaymentService {

    Payment processPayment(PaymentRequest paymentRequest);

    Payment getPaymentByBookingId(Long bookingId);

    Payment getPaymentByTransactionId(String transactionId);
}
