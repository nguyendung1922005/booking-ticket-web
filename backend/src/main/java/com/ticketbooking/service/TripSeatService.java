package com.ticketbooking.service;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.SeatMapResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.model.enums.SeatType;

import java.util.List;

public interface TripSeatService {
    List<TripSeatResponse> getSeatsByTrip(Long tripId);
    List<TripSeatResponse> getSeatsByTrip(Long tripId, String currentUserEmail, boolean isAdmin);
    SeatMapResponse getSeatMap(Long tripId, String currentUserEmail, boolean isAdmin);
    List<TripSeatResponse> suggestSeats(Long tripId, int count, SeatType seatType, String currentUserEmail);
    List<TripSeatResponse> holdSeats(Long userId, HoldSeatsRequest request);
    void releaseSeats(Long userId, List<Long> tripSeatIds);
    void releaseMyHoldsByTrip(Long userId, Long tripId);
    void releaseExpiredHolds();
}
