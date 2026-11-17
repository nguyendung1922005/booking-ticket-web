package com.ticketbooking.controller;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.model.enums.TripType;
import com.ticketbooking.service.TripService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
@Tag(name = "Trips", description = "Endpoints for searching and viewing trips (Flights and Buses)")
public class TripController {

    private final TripService tripService;

    @GetMapping
    @Operation(summary = "Get all trips", description = "Retrieve a list of all scheduled trips")
    public ResponseEntity<ApiResponse<List<TripResponse>>> getAllTrips() {
        List<TripResponse> trips = tripService.getAllTrips();
        return ResponseEntity.ok(ApiResponse.success(trips));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get trip by ID", description = "Retrieve detailed information about a specific trip")
    public ResponseEntity<ApiResponse<TripResponse>> getTripById(@PathVariable Long id) {
        TripResponse trip = tripService.getTripById(id);
        return ResponseEntity.ok(ApiResponse.success(trip));
    }

    @GetMapping("/search")
    @Operation(summary = "Search trips", description = "Search for flights or buses by origin, destination, date, and vehicle type")
    public ResponseEntity<ApiResponse<List<TripResponse>>> searchTrips(
            @RequestParam(required = false) @Parameter(description = "Origin city or airport") String origin,
            @RequestParam(required = false) @Parameter(description = "Destination city or airport") String destination,
            @RequestParam(required = false) @Parameter(description = "Trip type (FLIGHT or BUS)") TripType tripType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(description = "Departure date (YYYY-MM-DD)") LocalDate departureDate) {

        TripSearchRequest searchRequest = TripSearchRequest.builder()
                .origin(origin)
                .destination(destination)
                .tripType(tripType)
                .departureDate(departureDate)
                .build();

        List<TripResponse> results = tripService.searchTrips(searchRequest);
        return ResponseEntity.ok(ApiResponse.success(results));
    }
}
