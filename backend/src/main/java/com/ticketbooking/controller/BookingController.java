package com.ticketbooking.controller;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.BookingStatusResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.security.SecurityUtils;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.TripSeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Bookings", description = "Quản lý đơn đặt vé")
public class BookingController {

    private final BookingService bookingService;
    private final TripSeatService tripSeatService;
    private final JwtTokenProvider jwtTokenProvider;

    public BookingController(BookingService bookingService, TripSeatService tripSeatService,
            JwtTokenProvider jwtTokenProvider) {
        this.bookingService = bookingService;
        this.tripSeatService = tripSeatService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/hold")
    @Operation(summary = "Giữ ghế tạm 10 phút trước khi đặt vé")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> holdSeats(
            @RequestBody HoldSeatsRequest request, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(tripSeatService.holdSeats(userId, request)));
    }

    @PostMapping
    @Operation(summary = "Tạo đơn đặt vé mới")
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @RequestBody BookingRequest request, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(bookingService.createBooking(userId, request)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết đơn đặt vé theo ID")
    public ResponseEntity<ApiResponse<BookingResponse>> getBooking(
            @PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.getBookingById(id, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @GetMapping("/code/{code}")
    @Operation(summary = "Tra cứu đơn đặt vé theo mã")
    public ResponseEntity<ApiResponse<BookingResponse>> getBookingByCode(
            @PathVariable String code, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.getBookingByCode(code, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @GetMapping("/{bookingCode}/status")
    @Operation(summary = "Kiểm tra trạng thái thanh toán của đơn theo mã (dùng để polling)")
    public ResponseEntity<ApiResponse<BookingStatusResponse>> getBookingStatus(
            @PathVariable String bookingCode, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.getBookingStatusByCode(bookingCode, userId, SecurityUtils.isCurrentUserAdmin())
        ));
    }

    @GetMapping("/my")
    @Operation(summary = "Lấy danh sách đơn đặt vé của tôi")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getMyBookings(HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(bookingService.getBookingsByUser(userId)));
    }

    @DeleteMapping("/{id}/cancel")
    @Operation(summary = "Hủy đơn đặt vé")
    public ResponseEntity<ApiResponse<Void>> cancelBooking(@PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        bookingService.cancelBooking(id, userId, SecurityUtils.isCurrentUserAdmin());
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy đơn đặt vé", null));
    }
}
