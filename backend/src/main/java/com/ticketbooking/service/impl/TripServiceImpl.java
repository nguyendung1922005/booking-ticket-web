package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Trip;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.service.TripService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TripServiceImpl implements TripService {

    private final TripRepository tripRepository;
    private final SeatRepository seatRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> searchTrips(TripSearchRequest searchRequest) {
        log.info("Searching trips with criteria: {}", searchRequest);

        LocalDateTime startDateTime = null;
        LocalDateTime endDateTime = null;

        if (searchRequest.getDepartureDate() != null) {
            startDateTime = searchRequest.getDepartureDate().atStartOfDay();
            endDateTime = searchRequest.getDepartureDate().atTime(LocalTime.MAX);
        }

        List<Trip> trips = tripRepository.searchTrips(
                searchRequest.getOrigin(),
                searchRequest.getDestination(),
                searchRequest.getTripType(),
                startDateTime,
                endDateTime
        );

        return trips.stream()
                .map(this::mapToTripResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TripResponse getTripById(Long id) {
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", "id", id));
        return mapToTripResponse(trip);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> getAllTrips() {
        return tripRepository.findAll().stream()
                .map(this::mapToTripResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Trip createTrip(Trip trip) {
        // TODO: Validate route, vehicle availability, and schedule conflict logic
        return tripRepository.save(trip);
    }

    @Override
    @Transactional
    public Trip updateTrip(Long id, Trip tripDetails) {
        Trip existingTrip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", "id", id));

        // TODO: Update fields according to business logic
        existingTrip.setTripNumber(tripDetails.getTripNumber());
        existingTrip.setTripType(tripDetails.getTripType());
        existingTrip.setDepartureTime(tripDetails.getDepartureTime());
        existingTrip.setArrivalTime(tripDetails.getArrivalTime());
        existingTrip.setBasePrice(tripDetails.getBasePrice());
        existingTrip.setStatus(tripDetails.getStatus());

        return tripRepository.save(existingTrip);
    }

    @Override
    @Transactional
    public void deleteTrip(Long id) {
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", "id", id));
        // TODO: Check if trip has active bookings before deletion
        tripRepository.delete(trip);
    }

    private TripResponse mapToTripResponse(Trip trip) {
        int availableSeats = 0;
        int totalSeats = 0;

        if (trip.getVehicle() != null) {
            totalSeats = trip.getVehicle().getTotalSeats() != null ? trip.getVehicle().getTotalSeats() : 0;
            availableSeats = seatRepository.findAvailableSeatsForTrip(trip.getVehicle().getId(), trip.getId()).size();
        }

        return TripResponse.builder()
                .id(trip.getId())
                .tripNumber(trip.getTripNumber())
                .tripType(trip.getTripType())
                .routeId(trip.getRoute() != null ? trip.getRoute().getId() : null)
                .origin(trip.getRoute() != null ? trip.getRoute().getOrigin() : null)
                .destination(trip.getRoute() != null ? trip.getRoute().getDestination() : null)
                .durationMinutes(trip.getRoute() != null ? trip.getRoute().getEstimatedDurationMinutes() : null)
                .vehicleId(trip.getVehicle() != null ? trip.getVehicle().getId() : null)
                .vehicleName(trip.getVehicle() != null ? trip.getVehicle().getName() : null)
                .vehicleCode(trip.getVehicle() != null ? trip.getVehicle().getCode() : null)
                .departureTime(trip.getDepartureTime())
                .arrivalTime(trip.getArrivalTime())
                .basePrice(trip.getBasePrice())
                .status(trip.getStatus())
                .availableSeats(availableSeats)
                .totalSeats(totalSeats)
                .build();
    }
}
