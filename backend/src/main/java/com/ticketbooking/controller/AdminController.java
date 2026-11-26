package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.TicketRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Thống kê doanh thu và quản lý hệ thống")
public class AdminController {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;

    @GetMapping("/stats")
    @Operation(summary = "Thống kê doanh thu và vé bán theo khoảng thời gian")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStats(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(23, 59, 59);
        BigDecimal revenue = bookingRepository.sumRevenueByDateRange(fromDt, toDt);
        Long bookingCount = bookingRepository.countPaidBookings(fromDt, toDt);
        Long ticketCount = ticketRepository.countActiveTicketsByDateRange(fromDt, toDt);
        Map<String, Object> stats = Map.of(
                "from", from.toString(),
                "to", to.toString(),
                "totalRevenue", revenue,
                "paidBookingCount", bookingCount,
                "activeTicketCount", ticketCount
        );
        return ResponseEntity.ok(ApiResponse.ok(stats));
    }
}
