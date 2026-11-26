package com.ticketbooking.service;

import com.ticketbooking.dto.response.TicketResponse;
import java.util.List;

public interface TicketService {
    List<TicketResponse> getTicketsByBooking(Long bookingId);
    TicketResponse getTicketById(Long id);
    void cancelTicket(Long id, Long userId);
}
