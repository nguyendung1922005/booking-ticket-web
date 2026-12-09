package com.ticketbooking.controller;

import com.ticketbooking.dto.request.TripRequest;
import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.SeatMapResponse;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.dto.response.TripSearchOptionsResponse;
import com.ticketbooking.dto.response.TripSearchPageResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.security.SecurityUtils;
import com.ticketbooking.service.TripSeatService;
import com.ticketbooking.service.TripService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
@Tag(name = "Trips", description = "Quản lý chuyến đi & Tìm kiếm nâng cao")
public class TripController {

    private final TripService tripService;
    private final TripSeatService tripSeatService;

    @GetMapping
    @Operation(summary = "Lấy tất cả chuyến đi")
    public ResponseEntity<ApiResponse<List<TripResponse>>> getAllTrips() {
        return ResponseEntity.ok(ApiResponse.ok(tripService.getAllTrips()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết chuyến đi theo ID")
    public ResponseEntity<ApiResponse<TripResponse>> getTripById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.getTripById(id)));
    }

    @GetMapping("/{id}/seats")
    @Operation(summary = "Lấy danh sách ghế của chuyến đi theo ID")
    public ResponseEntity<ApiResponse<List<TripSeatResponse>>> getTripSeats(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                tripSeatService.getSeatsByTrip(
                        id,
                        SecurityUtils.getCurrentUserEmail(),
                        SecurityUtils.isCurrentUserAdmin()
                )
        ));
    }

    @GetMapping("/{id}/seat-map")
    @Operation(summary = "Lấy sơ đồ ghế đầy đủ của chuyến đi theo ID")
    public ResponseEntity<ApiResponse<SeatMapResponse>> getTripSeatMap(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                tripSeatService.getSeatMap(
                        id,
                        SecurityUtils.getCurrentUserEmail(),
                        SecurityUtils.isCurrentUserAdmin()
                )
        ));
    }

    @GetMapping("/search-options")
    @Operation(summary = "Lấy dữ liệu gợi ý cho bộ lọc tìm kiếm nâng cao (điểm đi/đến, tuyến phổ biến, phương tiện, khoảng giá)")
    public ResponseEntity<ApiResponse<TripSearchOptionsResponse>> getSearchOptions() {
        return ResponseEntity.ok(ApiResponse.ok(tripService.getSearchOptions()));
    }

    @PostMapping("/search")
    @Operation(summary = "Tìm kiếm chuyến đi nâng cao (POST JSON)")
    public ResponseEntity<ApiResponse<List<TripResponse>>> searchTrips(
            @RequestBody(required = false) TripSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.searchTrips(request)));
    }

    @GetMapping("/search")
    @Operation(summary = "Tìm kiếm chuyến đi nâng cao (GET query params)")
    public ResponseEntity<ApiResponse<List<TripResponse>>> searchTripsGet(
            @ModelAttribute TripSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.searchTrips(request)));
    }

    @PostMapping("/search/paged")
    @Operation(summary = "Tìm kiếm chuyến đi nâng cao có phân trang và thống kê bộ lọc")
    public ResponseEntity<ApiResponse<TripSearchPageResponse>> searchTripsPaged(
            @RequestBody(required = false) TripSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.searchTripsPaged(request)));
    }

    @GetMapping("/search/paged")
    @Operation(summary = "Tìm kiếm chuyến đi nâng cao có phân trang (GET query params)")
    public ResponseEntity<ApiResponse<TripSearchPageResponse>> searchTripsPagedGet(
            @ModelAttribute TripSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.searchTripsPaged(request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @Operation(summary = "[ADMIN] Tạo chuyến đi mới")
    public ResponseEntity<ApiResponse<TripResponse>> createTrip(@RequestBody TripRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo chuyến đi mới", tripService.createTrip(request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @Operation(summary = "[ADMIN] Cập nhật chuyến đi")
    public ResponseEntity<ApiResponse<TripResponse>> updateTrip(@PathVariable Long id,
            @RequestBody TripRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật chuyến đi", tripService.updateTrip(id, request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Operation(summary = "[ADMIN] Xóa chuyến đi")
    public ResponseEntity<ApiResponse<Void>> deleteTrip(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa chuyến đi", null));
    }
}
