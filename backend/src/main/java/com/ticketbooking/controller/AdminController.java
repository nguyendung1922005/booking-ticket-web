package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.model.Route;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.User;
import com.ticketbooking.model.Vehicle;
import com.ticketbooking.repository.RouteRepository;
import com.ticketbooking.repository.VehicleRepository;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.TripService;
import com.ticketbooking.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Management", description = "Endpoints for administrators to manage routes, vehicles, schedules, bookings, and users")
@SecurityRequirement(name = "Bearer Authentication")
public class AdminController {

    private final RouteRepository routeRepository;
    private final VehicleRepository vehicleRepository;
    private final TripService tripService;
    private final BookingService bookingService;
    private final UserService userService;

    // --- Route Management ---
    @GetMapping("/routes")
    @Operation(summary = "Get all routes", description = "Retrieve list of all travel routes")
    public ResponseEntity<ApiResponse<List<Route>>> getAllRoutes() {
        return ResponseEntity.ok(ApiResponse.success(routeRepository.findAll()));
    }

    @PostMapping("/routes")
    @Operation(summary = "Create route", description = "Add a new route to the system")
    public ResponseEntity<ApiResponse<Route>> createRoute(@RequestBody Route route) {
        Route created = routeRepository.save(route);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Route created successfully", created));
    }

    @DeleteMapping("/routes/{id}")
    @Operation(summary = "Delete route", description = "Remove a route by ID")
    public ResponseEntity<ApiResponse<Void>> deleteRoute(@PathVariable Long id) {
        routeRepository.deleteById(id);
        return ResponseEntity.ok(ApiResponse.success("Route deleted successfully", null));
    }

    // --- Vehicle Management ---
    @GetMapping("/vehicles")
    @Operation(summary = "Get all vehicles", description = "Retrieve list of all planes and buses")
    public ResponseEntity<ApiResponse<List<Vehicle>>> getAllVehicles() {
        return ResponseEntity.ok(ApiResponse.success(vehicleRepository.findAll()));
    }

    @PostMapping("/vehicles")
    @Operation(summary = "Create vehicle", description = "Register a new vehicle (aircraft or bus)")
    public ResponseEntity<ApiResponse<Vehicle>> createVehicle(@RequestBody Vehicle vehicle) {
        Vehicle created = vehicleRepository.save(vehicle);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Vehicle created successfully", created));
    }

    @DeleteMapping("/vehicles/{id}")
    @Operation(summary = "Delete vehicle", description = "Remove a vehicle by ID")
    public ResponseEntity<ApiResponse<Void>> deleteVehicle(@PathVariable Long id) {
        vehicleRepository.deleteById(id);
        return ResponseEntity.ok(ApiResponse.success("Vehicle deleted successfully", null));
    }

    // --- Schedule / Trip Management ---
    @PostMapping("/trips")
    @Operation(summary = "Create trip schedule", description = "Schedule a new flight or bus trip")
    public ResponseEntity<ApiResponse<Trip>> createTrip(@RequestBody Trip trip) {
        Trip created = tripService.createTrip(trip);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Trip scheduled successfully", created));
    }

    @PutMapping("/trips/{id}")
    @Operation(summary = "Update trip schedule", description = "Update schedule details of an existing trip")
    public ResponseEntity<ApiResponse<Trip>> updateTrip(@PathVariable Long id, @RequestBody Trip trip) {
        Trip updated = tripService.updateTrip(id, trip);
        return ResponseEntity.ok(ApiResponse.success("Trip updated successfully", updated));
    }

    @DeleteMapping("/trips/{id}")
    @Operation(summary = "Delete trip schedule", description = "Cancel and remove a trip schedule")
    public ResponseEntity<ApiResponse<Void>> deleteTrip(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return ResponseEntity.ok(ApiResponse.success("Trip deleted successfully", null));
    }

    // --- Booking Management ---
    @GetMapping("/bookings")
    @Operation(summary = "Get all bookings", description = "Retrieve all reservations made across the system")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getAllBookings() {
        return ResponseEntity.ok(ApiResponse.success(bookingService.getAllBookings()));
    }

    // --- User Management ---
    @GetMapping("/users")
    @Operation(summary = "Get all users", description = "Retrieve list of all registered accounts")
    public ResponseEntity<ApiResponse<List<User>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success(userService.getAllUsers()));
    }

    @DeleteMapping("/users/{id}")
    @Operation(summary = "Delete user", description = "Delete a user account by ID")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully", null));
    }
}
