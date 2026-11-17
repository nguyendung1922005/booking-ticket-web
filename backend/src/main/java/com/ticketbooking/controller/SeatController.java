package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.model.enums.SeatStatus;
import com.ticketbooking.service.SeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/seats")
@RequiredArgsConstructor
@Tag(name = "Seats", description = "Endpoints for checking and choosing seats")
public class SeatController {

    private final SeatService seatService;

    @GetMapping("/vehicle/{vehicleId}")
    @Operation(summary = "Get seats by vehicle", description = "Retrieve all seats configured for a vehicle")
    public ResponseEntity<ApiResponse<List<SeatResponse>>> getSeatsByVehicle(@PathVariable Long vehicleId) {
        List<SeatResponse> seats = seatService.getSeatsByVehicleId(vehicleId);
        return ResponseEntity.ok(ApiResponse.success(seats));
    }

    @GetMapping("/trip/{tripId}")
    @Operation(summary = "Get seats for trip", description = "Retrieve seat map and current availability for a specific trip")
    public ResponseEntity<ApiResponse<List<SeatResponse>>> getSeatsForTrip(@PathVariable Long tripId) {
        List<SeatResponse> seats = seatService.getAvailableSeatsForTrip(tripId);
        return ResponseEntity.ok(ApiResponse.success(seats));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update seat status", description = "Admin endpoint to update seat availability status")
    public ResponseEntity<ApiResponse<SeatResponse>> updateSeatStatus(
            @PathVariable Long id,
            @RequestParam SeatStatus status) {
        SeatResponse seat = seatService.updateSeatStatus(id, status);
        return ResponseEntity.ok(ApiResponse.success("Seat status updated", seat));
    }
}
