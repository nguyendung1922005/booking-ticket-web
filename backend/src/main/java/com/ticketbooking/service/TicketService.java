package com.ticketbooking.service;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;

import java.util.List;

public interface TicketService {
    /**
     * Đảm bảo mỗi ghế đã thanh toán của đơn có một vé ACTIVE (giữ nguyên vé đã tạo kèm thông tin hành khách khi đặt đơn,
     * sinh vé mới cho ghế còn thiếu). Caller phải đang giữ khóa Booking và TripSeat.
     */
    List<Ticket> issueTicketsForPaidBooking(Booking booking, List<TripSeat> bookedSeats);

    List<TicketResponse> getMyTickets(Long userId);
    List<TicketResponse> getTicketsByBooking(Long bookingId, Long userId, boolean isAdmin);
    TicketResponse getTicketById(Long id, Long userId, boolean isAdmin);
    TicketResponse getTicketByCode(String ticketCode, Long userId, boolean isAdmin);
    byte[] generateTicketPdf(Long id, Long userId, boolean isAdmin);
    byte[] generateBookingPdf(Long bookingId, Long userId, boolean isAdmin);
    void cancelTicket(Long id, Long userId, boolean isAdmin);
}
