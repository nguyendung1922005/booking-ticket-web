package com.ticketbooking.controller;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.request.SepayWebhookRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.dto.response.SepayConfigResponse;
import com.ticketbooking.dto.response.SepayWebhookResponse;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.security.SecurityUtils;
import com.ticketbooking.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Thanh toán vé (Idempotency-Key)")
public class PaymentController {

    private final PaymentService paymentService;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping({"", "/process"})
    @Operation(summary = "Xử lý thanh toán (idempotency_key tránh double-submit)")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> pay(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestBody PaymentRequest request,
            HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        if (request != null && StringUtils.hasText(idempotencyKeyHeader)) {
            request.setIdempotencyKey(idempotencyKeyHeader.trim());
        }
        return ResponseEntity.ok(ApiResponse.ok(
                paymentService.processPayment(userId, SecurityUtils.isCurrentUserAdmin(), request)
        ));
    }

    @PostMapping("/sepay-webhook")
    @Operation(summary = "Webhook SePay (public, xác thực bằng Authorization: Apikey <SEPAY_API_KEY>)")
    public ResponseEntity<SepayWebhookResponse> sepayWebhook(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody SepayWebhookRequest request) {
        return ResponseEntity.ok(paymentService.handleSepayWebhook(authorization, request));
    }

    @GetMapping("/sepay-config")
    @Operation(summary = "Thông tin tài khoản nhận tiền SePay để dựng mã QR")
    public ResponseEntity<ApiResponse<SepayConfigResponse>> sepayConfig() {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.getSepayConfig()));
    }

    @GetMapping("/idempotency/{key}")
    @Operation(summary = "Tra cứu giao dịch theo idempotency_key")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> getByKey(
            @PathVariable String key, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                paymentService.getByIdempotencyKey(key, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }
}
