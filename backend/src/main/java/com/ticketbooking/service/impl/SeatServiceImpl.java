package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.SeatStatus;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.service.SeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeatServiceImpl implements SeatService {

    private final SeatRepository seatRepository;
    private final TripRepository tripRepository;
    private final TicketRepository ticketRepository;

    @Override
    @Transactional(readOnly = true)
    public List<SeatResponse> getSeatsByVehicleId(Long vehicleId) {
        return seatRepository.findByVehicleId(vehicleId).stream()
                .map(this::mapToSeatResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SeatResponse> getAvailableSeatsForTrip(Long tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", "id", tripId));

        Long vehicleId = trip.getVehicle().getId();
        List<Seat> allSeats = seatRepository.findByVehicleId(vehicleId);

        // Find seats that have active tickets for this trip
        Set<Long> bookedSeatIds = ticketRepository.findByBookingId(tripId).stream()
                .map(t -> t.getSeat().getId())
                .collect(Collectors.toSet());

        return allSeats.stream().map(seat -> {
            boolean isBooked = bookedSeatIds.contains(seat.getId());
            return SeatResponse.builder()
                    .id(seat.getId())
                    .seatNumber(seat.getSeatNumber())
                    .seatClass(seat.getSeatClass())
                    .status(isBooked ? SeatStatus.BOOKED : seat.getStatus())
                    .vehicleId(vehicleId)
                    .isAvailable(!isBooked && seat.getStatus() == SeatStatus.AVAILABLE)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SeatResponse updateSeatStatus(Long seatId, SeatStatus status) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat", "id", seatId));

        // TODO: Handle seat lock / expiration mechanism for real-time reservation
        seat.setStatus(status);
        Seat updated = seatRepository.save(seat);
        return mapToSeatResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Seat getSeatById(Long seatId) {
        return seatRepository.findById(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat", "id", seatId));
    }

    private SeatResponse mapToSeatResponse(Seat seat) {
        return SeatResponse.builder()
                .id(seat.getId())
                .seatNumber(seat.getSeatNumber())
                .seatClass(seat.getSeatClass())
                .status(seat.getStatus())
                .vehicleId(seat.getVehicle() != null ? seat.getVehicle().getId() : null)
                .isAvailable(seat.getStatus() == SeatStatus.AVAILABLE)
                .build();
    }
}
