package com.ticketbooking.service;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.model.Ticket;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface TicketService {

    TicketResponse getTicketById(Long id);

    Ticket getTicketEntityById(Long id);

    TicketResponse getTicketByNumber(String ticketNumber);

    List<TicketResponse> getTicketsByBookingId(Long bookingId);

    ByteArrayInputStream generateTicketPdf(Long ticketId);
}
