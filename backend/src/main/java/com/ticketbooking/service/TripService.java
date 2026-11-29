package com.ticketbooking.service;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.dto.response.TripSearchOptionsResponse;
import com.ticketbooking.dto.response.TripSearchPageResponse;
import com.ticketbooking.model.Trip;

import java.util.List;

public interface TripService {
    List<TripResponse> searchTrips(TripSearchRequest request);
    TripSearchPageResponse searchTripsPaged(TripSearchRequest request);
    TripSearchOptionsResponse getSearchOptions();
    TripResponse getTripById(Long id);
    List<TripResponse> getAllTrips();
    TripResponse createTrip(Trip trip);
    TripResponse updateTrip(Long id, Trip trip);
    void deleteTrip(Long id);
}
