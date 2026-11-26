package com.ticketbooking.service;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.TripSeatResponse;

import java.util.List;

public interface TripSeatService {
    List<TripSeatResponse> getSeatsByTrip(Long tripId);
    List<TripSeatResponse> holdSeats(Long userId, HoldSeatsRequest request);
    void releaseSeats(Long userId, List<Long> tripSeatIds);
    void releaseExpiredHolds();
}
