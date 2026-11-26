package com.ticketbooking.service;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.model.Trip;

import java.util.List;

public interface TripService {
    List<TripResponse> searchTrips(TripSearchRequest request);
    TripResponse getTripById(Long id);
    List<TripResponse> getAllTrips();
    TripResponse createTrip(Trip trip);
    TripResponse updateTrip(Long id, Trip trip);
    void deleteTrip(Long id);
}
