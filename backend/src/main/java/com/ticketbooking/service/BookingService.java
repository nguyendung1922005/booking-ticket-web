package com.ticketbooking.service;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;

import java.util.List;

public interface BookingService {
    BookingResponse createBooking(Long userId, BookingRequest request);
    BookingResponse getBookingById(Long id, Long userId, boolean isAdmin);
    BookingResponse getBookingByCode(String code, Long userId, boolean isAdmin);
    List<BookingResponse> getBookingsByUser(Long userId);
    void cancelBooking(Long id, Long userId, boolean isAdmin);
}
