package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final BookingRepository bookingRepository;
    private final TripSeatRepository tripSeatRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getTicketsByBooking(Long bookingId, Long userId, boolean isAdmin) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        if (!isAdmin && !booking.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem vé của đơn đặt vé này");
        }
        return ticketRepository.findByBookingIdWithTripSeat(bookingId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketById(Long id, Long userId, boolean isAdmin) {
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!isAdmin && !ticket.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem vé này");
        }
        return toResponse(ticket);
    }

    @Override
    @Transactional
    public void cancelTicket(Long id, Long userId, boolean isAdmin) {
        Ticket initialTicket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));

        // Thứ tự khóa chuẩn Booking -> TripSeat
        Booking booking = bookingRepository.findByIdForUpdate(initialTicket.getBooking().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        if (!isAdmin && !booking.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền hủy vé này");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            throw new ConflictException("Đơn đặt vé đã bị hủy hoặc hết hạn");
        }
        if (booking.getStatus() == BookingStatus.PROCESSING) {
            throw new ConflictException("Đơn đặt vé đang xử lý thanh toán, vui lòng thử lại sau");
        }
        if (booking.getTrip().getStatus() == TripStatus.DEPARTED) {
            throw new ConflictException("Chuyến đi đã khởi hành, không thể hủy vé");
        }

        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            throw new ConflictException("Vé này đã được hủy trước đó");
        }

        TripSeat tripSeat = tripSeatRepository.findByIdWithLock(ticket.getTripSeat().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ghế của vé"));

        ticket.setStatus(TicketStatus.CANCELLED);
        ticketRepository.save(ticket);

        tripSeat.setStatus(TripSeatStatus.AVAILABLE);
        tripSeat.setLockedByUser(null);
        tripSeat.setLockedUntil(null);
        tripSeatRepository.save(tripSeat);

        List<Ticket> bookingTickets = ticketRepository.findByBookingId(booking.getId());
        boolean allCancelled = bookingTickets.stream().allMatch(t -> t.getStatus() == TicketStatus.CANCELLED);
        if (allCancelled) {
            booking.setStatus(BookingStatus.CANCELLED);
            bookingRepository.save(booking);
        }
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
