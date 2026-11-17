package com.ticketbooking.service;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;

import java.util.List;

public interface BookingService {

    BookingResponse createBooking(BookingRequest bookingRequest, String currentUsername);

    BookingResponse getBookingById(Long id);

    BookingResponse getBookingByReference(String reference);

    List<BookingResponse> getBookingsByUsername(String username);

    BookingResponse cancelBooking(Long id, String currentUsername);

    List<BookingResponse> getAllBookings();
}
