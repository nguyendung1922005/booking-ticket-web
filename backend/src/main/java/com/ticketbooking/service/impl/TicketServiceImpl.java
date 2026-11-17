package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.service.TicketService;
import com.ticketbooking.util.TicketPdfGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final TicketPdfGenerator ticketPdfGenerator;

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketById(Long id) {
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", id));
        return mapToTicketResponse(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public Ticket getTicketEntityById(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", id));
    }

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketByNumber(String ticketNumber) {
        Ticket ticket = ticketRepository.findByTicketNumber(ticketNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "ticketNumber", ticketNumber));
        return mapToTicketResponse(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getTicketsByBookingId(Long bookingId) {
        return ticketRepository.findByBookingId(bookingId).stream()
                .map(this::mapToTicketResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ByteArrayInputStream generateTicketPdf(Long ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));
        return ticketPdfGenerator.generateTicketPdf(ticket);
    }

    private TicketResponse mapToTicketResponse(Ticket ticket) {
        return TicketResponse.builder()
                .id(ticket.getId())
                .ticketNumber(ticket.getTicketNumber())
                .bookingReference(ticket.getBooking() != null ? ticket.getBooking().getBookingReference() : null)
                .passengerName(ticket.getPassengerName())
                .passengerIdCard(ticket.getPassengerIdCard())
                .seatId(ticket.getSeat() != null ? ticket.getSeat().getId() : null)
                .seatNumber(ticket.getSeat() != null ? ticket.getSeat().getSeatNumber() : null)
                .seatClass(ticket.getSeat() != null ? ticket.getSeat().getSeatClass() : null)
                .price(ticket.getPrice())
                .tripNumber(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getTripNumber() : null)
                .origin(ticket.getBooking() != null && ticket.getBooking().getTrip() != null && ticket.getBooking().getTrip().getRoute() != null ? ticket.getBooking().getTrip().getRoute().getOrigin() : null)
                .destination(ticket.getBooking() != null && ticket.getBooking().getTrip() != null && ticket.getBooking().getTrip().getRoute() != null ? ticket.getBooking().getTrip().getRoute().getDestination() : null)
                .departureTime(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getDepartureTime() : null)
                .arrivalTime(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getArrivalTime() : null)
                .issuedAt(ticket.getIssuedAt())
                .build();
    }
}
