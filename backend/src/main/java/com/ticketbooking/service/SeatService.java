package com.ticketbooking.service;

import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.enums.SeatStatus;

import java.util.List;

public interface SeatService {

    List<SeatResponse> getSeatsByVehicleId(Long vehicleId);

    List<SeatResponse> getAvailableSeatsForTrip(Long tripId);

    SeatResponse updateSeatStatus(Long seatId, SeatStatus status);

    Seat getSeatById(Long seatId);
}
