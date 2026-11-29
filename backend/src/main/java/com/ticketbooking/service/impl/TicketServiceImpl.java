package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getTicketsByBooking(Long bookingId) {
        return ticketRepository.findByBookingId(bookingId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketById(Long id) {
        return toResponse(ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé")));
    }

    @Override
    @Transactional
    public void cancelTicket(Long id, Long userId) {
        Ticket t = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        t.setStatus(TicketStatus.CANCELLED);
        ticketRepository.save(t);
    }

    private TicketResponse toResponse(Ticket t) {
        return TicketResponse.builder()
                .id(t.getId())
                .ticketCode(t.getTicketCode())
                .bookingCode(t.getBooking().getBookingCode())
                .seatNumber(t.getTripSeat().getSeat().getSeatNumber())
                .seatType(t.getTripSeat().getSeat().getSeatType().name())
                .passengerName(t.getPassengerName())
                .passengerPhone(t.getPassengerPhone())
                .passengerIdCard(t.getPassengerIdCard())
                .price(t.getPrice())
                .status(t.getStatus())
                .origin(t.getBooking().getTrip().getRoute().getOrigin())
                .destination(t.getBooking().getTrip().getRoute().getDestination())
                .departureTime(t.getBooking().getTrip().getDepartureTime().toString())
                .vehicleName(t.getBooking().getTrip().getVehicle().getName())
                .build();
    }
}
