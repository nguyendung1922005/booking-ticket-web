package com.ticketbooking.controller;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Thanh toán vé (Idempotency-Key)")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @Operation(summary = "Xử lý thanh toán (idempotency_key tránh double-submit)")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> pay(@RequestBody PaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.processPayment(request)));
    }

    @GetMapping("/idempotency/{key}")
    @Operation(summary = "Tra cứu giao dịch theo idempotency_key")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> getByKey(@PathVariable String key) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.getByIdempotencyKey(key)));
    }
}
