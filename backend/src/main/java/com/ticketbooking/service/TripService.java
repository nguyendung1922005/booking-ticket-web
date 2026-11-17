package com.ticketbooking.service;

import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.model.Trip;

import java.util.List;

public interface TripService {

    List<TripResponse> searchTrips(TripSearchRequest searchRequest);

    TripResponse getTripById(Long id);

    List<TripResponse> getAllTrips();

    Trip createTrip(Trip trip);

    Trip updateTrip(Long id, Trip tripDetails);

    void deleteTrip(Long id);
}
