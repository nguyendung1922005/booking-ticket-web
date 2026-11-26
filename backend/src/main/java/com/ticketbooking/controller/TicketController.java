package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Lấy vé theo đơn đặt vé")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getTicketsByBooking(@PathVariable Long bookingId) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getTicketsByBooking(bookingId)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết vé")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicket(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getTicketById(id)));
    }

    @DeleteMapping("/{id}/cancel")
    @Operation(summary = "Hủy vé")
    public ResponseEntity<ApiResponse<Void>> cancelTicket(@PathVariable Long id) {
        ticketService.cancelTicket(id, null);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy vé", null));
    }
}
