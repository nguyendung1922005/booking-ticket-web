package com.ticketbooking.controller;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TripResponse;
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
@Tag(name = "Trips", description = "Quản lý chuyến đi")
public class TripController {

    private final TripService tripService;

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

    @PostMapping("/search")
    @Operation(summary = "Tìm kiếm chuyến đi nâng cao (≥2 tiêu chí)")
    public ResponseEntity<ApiResponse<List<TripResponse>>> searchTrips(@RequestBody TripSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.searchTrips(request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @Operation(summary = "[ADMIN] Tạo chuyến đi mới")
    public ResponseEntity<ApiResponse<TripResponse>> createTrip(@RequestBody com.ticketbooking.model.Trip trip) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.createTrip(trip)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @Operation(summary = "[ADMIN] Cập nhật chuyến đi")
    public ResponseEntity<ApiResponse<TripResponse>> updateTrip(@PathVariable Long id,
            @RequestBody com.ticketbooking.model.Trip trip) {
        return ResponseEntity.ok(ApiResponse.ok(tripService.updateTrip(id, trip)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Operation(summary = "[ADMIN] Xóa chuyến đi")
    public ResponseEntity<ApiResponse<Void>> deleteTrip(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa chuyến đi", null));
    }
}
