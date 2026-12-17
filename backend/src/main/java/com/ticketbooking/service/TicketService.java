package com.ticketbooking.service;

import com.ticketbooking.dto.response.TicketResponse;

import java.util.List;

public interface TicketService {
    List<TicketResponse> getMyTickets(Long userId);
    List<TicketResponse> getTicketsByBooking(Long bookingId, Long userId, boolean isAdmin);
    TicketResponse getTicketById(Long id, Long userId, boolean isAdmin);
    TicketResponse getTicketByCode(String ticketCode, Long userId, boolean isAdmin);
    byte[] generateTicketPdf(Long id, Long userId, boolean isAdmin);
    byte[] generateBookingPdf(Long bookingId, Long userId, boolean isAdmin);
    void cancelTicket(Long id, Long userId, boolean isAdmin);
}
