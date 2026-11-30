package com.ticketbooking.controller;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.SeatMapResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.security.SecurityUtils;
import com.ticketbooking.service.TripSeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/trip-seats")
@RequiredArgsConstructor
@Tag(name = "Trip Seats", description = "Quản lý sơ đồ ghế theo chuyến (xem sơ đồ, giữ ghế, hủy giữ)")
public class TripSeatController {

    private final TripSeatService tripSeatService;
    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/trip/{tripId}")
    @Operation(summary = "Lấy danh sách ghế của một chuyến đi")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> getSeatsByTrip(@PathVariable Long tripId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tripSeatService.getSeatsByTrip(
                        tripId,
                        SecurityUtils.getCurrentUserEmail(),
                        SecurityUtils.isCurrentUserAdmin()
                )
        ));
    }

    @GetMapping("/trip/{tripId}/map")
    @Operation(summary = "Lấy đầy đủ thông tin sơ đồ ghế (chuyến đi, lưới ghế, thống kê, giữ ghế hiện tại)")
    public ResponseEntity<ApiResponse<SeatMapResponse>> getSeatMapByTrip(@PathVariable Long tripId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tripSeatService.getSeatMap(
                        tripId,
                        SecurityUtils.getCurrentUserEmail(),
                        SecurityUtils.isCurrentUserAdmin()
                )
        ));
    }

    @PostMapping("/hold")
    @Operation(summary = "Giữ ghế tạm 10 phút với khóa bi quan PESSIMISTIC_WRITE (cần đăng nhập)")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> holdSeats(
            @RequestBody HoldSeatsRequest request, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok(tripSeatService.holdSeats(userId, request)));
    }

    @PostMapping("/release")
    @Operation(summary = "Hủy giữ ghế đang chọn")
    public ResponseEntity<ApiResponse<Void>> releaseSeats(
            @RequestBody List<Long> tripSeatIds, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        tripSeatService.releaseSeats(userId, tripSeatIds);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy giữ ghế", null));
    }

    @DeleteMapping("/trip/{tripId}/my-holds")
    @Operation(summary = "Hủy tất cả ghế đang giữ của người dùng hiện tại trên chuyến đi")
    public ResponseEntity<ApiResponse<Void>> releaseMyHoldsByTrip(
            @PathVariable Long tripId, HttpServletRequest httpRequest) {
        Long userId = jwtTokenProvider.getUserIdFromRequest(httpRequest);
        tripSeatService.releaseMyHoldsByTrip(userId, tripId);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy toàn bộ ghế đang giữ trên chuyến", null));
    }
}
