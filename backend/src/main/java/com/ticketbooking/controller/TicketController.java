package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.security.SecurityUtils;
import com.ticketbooking.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Quản lý vé")
public class TicketController {

    private final TicketService ticketService;
    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Lấy vé theo đơn đặt vé")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getTicketsByBooking(
            @PathVariable Long bookingId, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getTicketsByBooking(bookingId, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết vé")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicket(
            @PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getTicketById(id, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @DeleteMapping("/{id}/cancel")
    @Operation(summary = "Hủy vé")
    public ResponseEntity<ApiResponse<Void>> cancelTicket(
            @PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        ticketService.cancelTicket(id, userId, SecurityUtils.isCurrentUserAdmin());
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy vé", null));
    }
}
