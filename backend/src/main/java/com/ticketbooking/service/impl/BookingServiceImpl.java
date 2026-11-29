package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.*;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.*;
import com.ticketbooking.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TicketRepository ticketRepository;

    @Override
    @Transactional
    public BookingResponse createBooking(Long userId, BookingRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        Trip trip = tripRepository.findById(request.getTripId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));

        // Kiểm tra ghế có đang HOLDING bởi user không
        List<TripSeat> tripSeats = tripSeatRepository.findAllByIds(request.getTripSeatIds());
        for (TripSeat ts : tripSeats) {
            if (ts.getStatus() != TripSeatStatus.HOLDING
                    || ts.getLockedByUser() == null
                    || !ts.getLockedByUser().getId().equals(userId)) {
                throw new BadRequestException("Ghế " + ts.getSeat().getSeatNumber() + " chưa được giữ hoặc đã hết hạn");
            }
        }

        // Tính tổng tiền
        BigDecimal total = tripSeats.stream()
                .map(ts -> trip.getBasePrice().add(ts.getSeat().getExtraPrice() != null ? ts.getSeat().getExtraPrice() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Tạo booking
        String bookingCode = "BK" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Booking booking = Booking.builder()
                .bookingCode(bookingCode).user(user).trip(trip)
                .totalAmount(total).status(BookingStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();
        bookingRepository.save(booking);

        // Tạo tickets + đánh dấu ghế BOOKED
        List<Ticket> tickets = new ArrayList<>();
        for (BookingRequest.PassengerInfo p : request.getPassengers()) {
            TripSeat ts = tripSeats.stream()
                    .filter(s -> s.getId().equals(p.getTripSeatId())).findFirst()
                    .orElseThrow(() -> new BadRequestException("TripSeat không hợp lệ"));
            BigDecimal price = trip.getBasePrice().add(ts.getSeat().getExtraPrice() != null ? ts.getSeat().getExtraPrice() : BigDecimal.ZERO);
            ts.setFinalPrice(price);
            ts.setStatus(TripSeatStatus.BOOKED);
            tripSeatRepository.save(ts);

            String ticketCode = "TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
            Ticket ticket = Ticket.builder()
                    .ticketCode(ticketCode)
                    .booking(booking).tripSeat(ts)
                    .passengerName(p.getPassengerName())
                    .passengerPhone(p.getPassengerPhone())
                    .passengerIdCard(p.getPassengerIdCard())
                    .price(price).status(TicketStatus.ACTIVE)
                    .build();
            tickets.add(ticketRepository.save(ticket));
        }

        return toResponse(booking, tickets);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        return toResponse(b, ticketRepository.findByBookingId(b.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingByCode(String code) {
        Booking b = bookingRepository.findByBookingCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        return toResponse(b, ticketRepository.findByBookingId(b.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByUser(Long userId) {
        return bookingRepository.findByUserId(userId).stream()
                .map(b -> toResponse(b, ticketRepository.findByBookingId(b.getId())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void cancelBooking(Long id, Long userId) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        if (!b.getUser().getId().equals(userId) && !userRepository.findById(userId)
                .map(u -> u.getRole().name().equals("ADMIN")).orElse(false)) {
            throw new BadRequestException("Không có quyền hủy đơn này");
        }
        b.setStatus(BookingStatus.CANCELLED);
        // Giải phóng ghế
        ticketRepository.findByBookingId(id).forEach(t -> {
            TripSeat ts = t.getTripSeat();
            ts.setStatus(TripSeatStatus.AVAILABLE);
            ts.setLockedByUser(null);
            ts.setLockedUntil(null);
            tripSeatRepository.save(ts);
            t.setStatus(TicketStatus.CANCELLED);
            ticketRepository.save(t);
        });
        bookingRepository.save(b);
    }

    private BookingResponse toResponse(Booking b, List<Ticket> tickets) {
        List<TicketResponse> ticketResponses = tickets.stream().map(t -> TicketResponse.builder()
                .id(t.getId())
                .ticketCode(t.getTicketCode())
                .bookingCode(b.getBookingCode())
                .seatNumber(t.getTripSeat().getSeat().getSeatNumber())
                .seatType(t.getTripSeat().getSeat().getSeatType().name())
                .passengerName(t.getPassengerName())
                .passengerPhone(t.getPassengerPhone())
                .passengerIdCard(t.getPassengerIdCard())
                .price(t.getPrice()).status(t.getStatus())
                .origin(b.getTrip().getRoute().getOrigin())
                .destination(b.getTrip().getRoute().getDestination())
                .departureTime(b.getTrip().getDepartureTime().toString())
                .vehicleName(b.getTrip().getVehicle().getName())
                .build()).collect(Collectors.toList());

        return BookingResponse.builder()
                .id(b.getId()).bookingCode(b.getBookingCode())
                .tripId(b.getTrip().getId())
                .origin(b.getTrip().getRoute().getOrigin())
                .destination(b.getTrip().getRoute().getDestination())
                .departureTime(b.getTrip().getDepartureTime())
                .totalAmount(b.getTotalAmount()).status(b.getStatus())
                .expiresAt(b.getExpiresAt())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .tickets(ticketResponses)
                .build();
    }
}
