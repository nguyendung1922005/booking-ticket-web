package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.TicketService;
import com.ticketbooking.util.TicketPdfGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final BookingRepository bookingRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TicketPdfGenerator ticketPdfGenerator;

    @Override
    @Transactional
    public List<Ticket> issueTicketsForPaidBooking(Booking booking, List<TripSeat> bookedSeats) {
        List<Ticket> existing = ticketRepository.findByBookingIdWithTripSeat(booking.getId());
        Map<Long, Ticket> activeBySeatId = existing.stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE && t.getTripSeat() != null)
                .collect(Collectors.toMap(t -> t.getTripSeat().getId(), t -> t, (a, b) -> a));

        List<Ticket> toCreate = new ArrayList<>();
        for (TripSeat seat : bookedSeats) {
            if (activeBySeatId.containsKey(seat.getId())) {
                continue;
            }
            toCreate.add(Ticket.builder()
                    .ticketCode("TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                    .booking(booking)
                    .tripSeat(seat)
                    .passengerName(booking.getUser().getFullName())
                    .passengerPhone(booking.getUser().getPhone())
                    .price(seat.getFinalPrice())
                    .status(TicketStatus.ACTIVE)
                    .build());
        }
        if (!toCreate.isEmpty()) {
            ticketRepository.saveAllAndFlush(toCreate);
        }
        return ticketRepository.findByBookingIdWithTripSeat(booking.getId()).stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getMyTickets(Long userId) {
        return ticketRepository.findByUserIdWithDetails(userId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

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
        Ticket ticket = ticketRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!isAdmin && !ticket.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem vé này");
        }
        return toResponse(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketByCode(String ticketCode, Long userId, boolean isAdmin) {
        Ticket ticket = ticketRepository.findByTicketCodeWithDetails(ticketCode != null ? ticketCode.trim() : "")
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé với mã: " + ticketCode));
        if (!isAdmin && !ticket.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem vé này");
        }
        return toResponse(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateTicketPdf(Long id, Long userId, boolean isAdmin) {
        Ticket ticket = ticketRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!isAdmin && !ticket.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xuất PDF vé này");
        }
        if (ticket.getBooking().getStatus() != BookingStatus.PAID) {
            throw new ConflictException("Chỉ có thể xuất thẻ lên chuyến cho đơn đặt vé đã thanh toán");
        }
        if (ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new ConflictException("Vé đã bị hủy, không thể xuất thẻ lên chuyến");
        }
        return ticketPdfGenerator.generateTicketPdf(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateBookingPdf(Long bookingId, Long userId, boolean isAdmin) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        if (!isAdmin && !booking.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xuất PDF đơn đặt vé này");
        }
        if (booking.getStatus() != BookingStatus.PAID) {
            throw new ConflictException("Chỉ có thể xuất thẻ lên chuyến cho đơn đặt vé đã thanh toán");
        }
        List<Ticket> activeTickets = ticketRepository.findByBookingIdWithTripSeat(bookingId).stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE)
                .toList();
        if (activeTickets.isEmpty()) {
            throw new ConflictException("Đơn đặt vé không còn vé hiệu lực để xuất PDF");
        }
        return ticketPdfGenerator.generateBookingPdf(booking, activeTickets);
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
        if (booking.getStatus() == BookingStatus.REFUND_NEEDED) {
            throw new ConflictException("Đơn đặt vé đang chờ hoàn tiền, không thể hủy");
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
        List<Ticket> remainingActive = bookingTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE)
                .toList();
        if (remainingActive.isEmpty()) {
            booking.setStatus(BookingStatus.CANCELLED);
        } else {
            BigDecimal updatedTotal = remainingActive.stream()
                    .map(Ticket::getPrice)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            booking.setTotalAmount(updatedTotal);
        }
        bookingRepository.save(booking);
    }

    private TicketResponse toResponse(Ticket t) {
        Booking booking = t.getBooking();
        Trip trip = booking.getTrip();
        return TicketResponse.builder()
                .id(t.getId())
                .ticketCode(t.getTicketCode())
                .bookingId(booking.getId())
                .bookingCode(booking.getBookingCode())
                .bookingStatus(booking.getStatus())
                .tripId(trip.getId())
                .tripStatus(trip.getStatus())
                .seatNumber(t.getTripSeat().getSeat().getSeatNumber())
                .seatType(t.getTripSeat().getSeat().getSeatType().name())
                .passengerName(t.getPassengerName())
                .passengerPhone(t.getPassengerPhone())
                .passengerIdCard(t.getPassengerIdCard())
                .price(t.getPrice())
                .status(t.getStatus())
                .origin(trip.getRoute().getOrigin())
                .destination(trip.getRoute().getDestination())
                .departureTime(trip.getDepartureTime().toString())
                .arrivalTime(trip.getArrivalTime() != null ? trip.getArrivalTime().toString() : null)
                .vehicleName(trip.getVehicle().getName())
                .vehicleCode(trip.getVehicle().getCode())
                .vehicleType(trip.getVehicle().getType())
                .build();
    }
}
