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
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Quản lý vé & Xuất PDF Boarding Pass")
public class TicketController {

    private final TicketService ticketService;
    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/my")
    @Operation(summary = "Lấy danh sách tất cả vé của người dùng hiện tại")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getMyTickets(HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getMyTickets(userId)));
    }

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Lấy vé theo đơn đặt vé")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getTicketsByBooking(
            @PathVariable Long bookingId, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getTicketsByBooking(bookingId, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @GetMapping("/code/{ticketCode}")
    @Operation(summary = "Tra cứu vé theo mã vé")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicketByCode(
            @PathVariable String ticketCode, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getTicketByCode(ticketCode, userId, SecurityUtils.isCurrentUserAdmin())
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

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Xuất file PDF thẻ lên chuyến (Boarding Pass) theo ID vé")
    public ResponseEntity<byte[]> downloadTicketPdf(
            @PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        byte[] pdf = ticketService.generateTicketPdf(id, userId, SecurityUtils.isCurrentUserAdmin());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("boarding-pass-" + id + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/booking/{bookingId}/pdf")
    @Operation(summary = "Xuất file PDF toàn bộ thẻ lên chuyến của một đơn đặt vé")
    public ResponseEntity<byte[]> downloadBookingPdf(
            @PathVariable Long bookingId, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        byte[] pdf = ticketService.generateBookingPdf(bookingId, userId, SecurityUtils.isCurrentUserAdmin());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("booking-" + bookingId + "-tickets.pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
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
