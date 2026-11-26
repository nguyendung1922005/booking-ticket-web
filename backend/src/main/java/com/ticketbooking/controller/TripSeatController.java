package com.ticketbooking.controller;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.service.TripSeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

@RestController
@RequestMapping("/api/trip-seats")
@RequiredArgsConstructor
@Tag(name = "Trip Seats", description = "Quản lý ghế theo chuyến (giữ ghế, xem trạng thái)")
public class TripSeatController {

    private final TripSeatService tripSeatService;
    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/trip/{tripId}")
    @Operation(summary = "Lấy sơ đồ ghế của một chuyến đi")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> getSeatsByTrip(@PathVariable Long tripId) {
        return ResponseEntity.ok(ApiResponse.ok(tripSeatService.getSeatsByTrip(tripId)));
    }

    @PostMapping("/hold")
    @Operation(summary = "Giữ ghế tạm 10 phút (cần đăng nhập)")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> holdSeats(
            @RequestBody HoldSeatsRequest request, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(tripSeatService.holdSeats(userId, request)));
    }

    @PostMapping("/release")
    @Operation(summary = "Hủy giữ ghế")
    public ResponseEntity<ApiResponse<Void>> releaseSeats(
            @RequestBody List<Long> tripSeatIds, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        tripSeatService.releaseSeats(userId, tripSeatIds);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy giữ ghế", null));
    }
}
