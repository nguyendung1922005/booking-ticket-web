package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TripServiceImpl implements TripService {

    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;

    @Override
    public List<TripResponse> searchTrips(TripSearchRequest request) {
        LocalDateTime fromDate = null, toDate = null;
        if (request.getDepartureDate() != null) {
            fromDate = request.getDepartureDate().atStartOfDay();
            toDate = request.getDepartureDate().atTime(23, 59, 59);
        }
        Double min = request.getMinPrice(), max = request.getMaxPrice();
        return tripRepository.searchTrips(
                        request.getOrigin(), request.getDestination(),
                        fromDate, toDate, null, request.getVehicleType())
                .stream()
                .filter(t -> min == null || t.getBasePrice().doubleValue() >= min)
                .filter(t -> max == null || t.getBasePrice().doubleValue() <= max)
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public TripResponse getTripById(Long id) {
        return toResponse(tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi")));
    }

    @Override
    public List<TripResponse> getAllTrips() {
        return tripRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    public TripResponse createTrip(Trip trip) {
        return toResponse(tripRepository.save(trip));
    }

    @Override
    public TripResponse updateTrip(Long id, Trip updated) {
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));
        if (updated.getDepartureTime() != null) trip.setDepartureTime(updated.getDepartureTime());
        if (updated.getArrivalTime() != null) trip.setArrivalTime(updated.getArrivalTime());
        if (updated.getBasePrice() != null) trip.setBasePrice(updated.getBasePrice());
        if (updated.getStatus() != null) trip.setStatus(updated.getStatus());
        return toResponse(tripRepository.save(trip));
    }

    @Override
    public void deleteTrip(Long id) {
        tripRepository.deleteById(id);
    }

    private TripResponse toResponse(Trip t) {
        int available = tripSeatRepository.findByTripIdAndStatus(t.getId(), TripSeatStatus.AVAILABLE).size();
        return TripResponse.builder()
                .id(t.getId())
                .origin(t.getRoute().getOrigin())
                .destination(t.getRoute().getDestination())
                .durationMinutes(t.getRoute().getDurationMinutes())
                .departureTime(t.getDepartureTime())
                .arrivalTime(t.getArrivalTime())
                .basePrice(t.getBasePrice())
                .status(t.getStatus())
                .vehicleType(t.getVehicle().getType())
                .vehicleName(t.getVehicle().getName())
                .vehicleCode(t.getVehicle().getCode())
                .vehicleId(t.getVehicle().getId())
                .routeId(t.getRoute().getId())
                .availableSeats(available)
                .totalSeats(t.getVehicle().getTotalSeats())
                .build();
    }
}
