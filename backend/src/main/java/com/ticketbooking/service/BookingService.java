package com.ticketbooking.service;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.BookingStatusResponse;
import com.ticketbooking.model.enums.BookingStatus;

import java.util.List;

public interface BookingService {
    BookingResponse createBooking(Long userId, BookingRequest request);
    BookingResponse getBookingById(Long id, Long userId, boolean isAdmin);
    BookingResponse getBookingByCode(String code, Long userId, boolean isAdmin);
    BookingStatusResponse getBookingStatusByCode(String code, Long userId, boolean isAdmin);
    List<BookingResponse> getBookingsByUser(Long userId);
    List<BookingResponse> getAllBookings(BookingStatus status);
    void cancelBooking(Long id, Long userId, boolean isAdmin);
}
