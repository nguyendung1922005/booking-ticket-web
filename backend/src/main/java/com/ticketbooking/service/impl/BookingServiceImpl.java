package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.UnauthorizedException;
import com.ticketbooking.model.*;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.Role;
import com.ticketbooking.repository.*;
import com.ticketbooking.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final SeatRepository seatRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;

    @Override
    @Transactional
    public BookingResponse createBooking(BookingRequest bookingRequest, String currentUsername) {
        log.info("Creating booking for user: {}", currentUsername);

        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", currentUsername));

        Trip trip = tripRepository.findById(bookingRequest.getTripId())
                .orElseThrow(() -> new ResourceNotFoundException("Trip", "id", bookingRequest.getTripId()));

        List<Seat> seats = seatRepository.findAllById(bookingRequest.getSeatIds());
        if (seats.size() != bookingRequest.getSeatIds().size()) {
            throw new BadRequestException("One or more selected seats were not found");
        }

        // Check if any seat is already booked for this trip
        for (Seat seat : seats) {
            if (ticketRepository.existsBySeatIdAndBookingTripId(seat.getId(), trip.getId())) {
                throw new BadRequestException("Seat " + seat.getSeatNumber() + " is already booked for this trip");
            }
        }

        // Calculate total amount
        BigDecimal totalAmount = trip.getBasePrice().multiply(BigDecimal.valueOf(seats.size()));

        // Create booking
        String bookingReference = "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Booking booking = Booking.builder()
                .bookingReference(bookingReference)
                .user(user)
                .trip(trip)
                .status(BookingStatus.CONFIRMED)
                .totalAmount(totalAmount)
                .build();

        Booking savedBooking = bookingRepository.save(booking);

        // Create tickets
        List<Ticket> tickets = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            String passengerName = user.getFullName();
            String idCard = null;

            if (bookingRequest.getPassengers() != null && i < bookingRequest.getPassengers().size()) {
                var p = bookingRequest.getPassengers().get(i);
                if (p.getName() != null && !p.getName().isBlank()) {
                    passengerName = p.getName();
                }
                idCard = p.getIdCard();
            }

            Ticket ticket = Ticket.builder()
                    .ticketNumber("TK-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .booking(savedBooking)
                    .seat(seat)
                    .passengerName(passengerName)
                    .passengerIdCard(idCard)
                    .price(trip.getBasePrice())
                    .build();

            tickets.add(ticketRepository.save(ticket));
        }

        savedBooking.setTickets(tickets);

        // Create initial Payment record
        // TODO: Integrate actual payment gateway (VNPay, Momo, Stripe) if needed
        Payment payment = Payment.builder()
                .transactionId("TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .booking(savedBooking)
                .amount(totalAmount)
                .paymentMethod(bookingRequest.getPaymentMethod())
                .paymentStatus(PaymentStatus.COMPLETED)
                .build();
        paymentRepository.save(payment);
        savedBooking.setPayment(payment);

        return mapToBookingResponse(savedBooking);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));
        return mapToBookingResponse(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingByReference(String reference) {
        Booking booking = bookingRepository.findByBookingReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "reference", reference));
        return mapToBookingResponse(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));

        return bookingRepository.findByUserId(user.getId()).stream()
                .map(this::mapToBookingResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public BookingResponse cancelBooking(Long id, String currentUsername) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", currentUsername));

        if (!booking.getUser().getId().equals(currentUser.getId()) && currentUser.getRole() != Role.ROLE_ADMIN) {
            throw new UnauthorizedException("You are not authorized to cancel this booking");
        }

        // TODO: Handle refund processing logic
        booking.setStatus(BookingStatus.CANCELLED);
        if (booking.getPayment() != null) {
            booking.getPayment().setPaymentStatus(PaymentStatus.REFUNDED);
        }

        Booking updated = bookingRepository.save(booking);
        return mapToBookingResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings() {
        return bookingRepository.findAll().stream()
                .map(this::mapToBookingResponse)
                .collect(Collectors.toList());
    }

    private BookingResponse mapToBookingResponse(Booking booking) {
        List<TicketResponse> ticketResponses = booking.getTickets() != null
                ? booking.getTickets().stream().map(this::mapToTicketResponse).collect(Collectors.toList())
                : List.of();

        String paymentStatus = booking.getPayment() != null
                ? booking.getPayment().getPaymentStatus().name()
                : "PENDING";

        return BookingResponse.builder()
                .id(booking.getId())
                .bookingReference(booking.getBookingReference())
                .userId(booking.getUser() != null ? booking.getUser().getId() : null)
                .userName(booking.getUser() != null ? booking.getUser().getUsername() : null)
                .tripId(booking.getTrip() != null ? booking.getTrip().getId() : null)
                .tripNumber(booking.getTrip() != null ? booking.getTrip().getTripNumber() : null)
                .origin(booking.getTrip() != null && booking.getTrip().getRoute() != null ? booking.getTrip().getRoute().getOrigin() : null)
                .destination(booking.getTrip() != null && booking.getTrip().getRoute() != null ? booking.getTrip().getRoute().getDestination() : null)
                .departureTime(booking.getTrip() != null ? booking.getTrip().getDepartureTime() : null)
                .bookingDate(booking.getBookingDate())
                .status(booking.getStatus())
                .totalAmount(booking.getTotalAmount())
                .tickets(ticketResponses)
                .paymentStatus(paymentStatus)
                .build();
    }

    private TicketResponse mapToTicketResponse(Ticket ticket) {
        return TicketResponse.builder()
                .id(ticket.getId())
                .ticketNumber(ticket.getTicketNumber())
                .bookingReference(ticket.getBooking() != null ? ticket.getBooking().getBookingReference() : null)
                .passengerName(ticket.getPassengerName())
                .passengerIdCard(ticket.getPassengerIdCard())
                .seatId(ticket.getSeat() != null ? ticket.getSeat().getId() : null)
                .seatNumber(ticket.getSeat() != null ? ticket.getSeat().getSeatNumber() : null)
                .seatClass(ticket.getSeat() != null ? ticket.getSeat().getSeatClass() : null)
                .price(ticket.getPrice())
                .tripNumber(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getTripNumber() : null)
                .origin(ticket.getBooking() != null && ticket.getBooking().getTrip() != null && ticket.getBooking().getTrip().getRoute() != null ? ticket.getBooking().getTrip().getRoute().getOrigin() : null)
                .destination(ticket.getBooking() != null && ticket.getBooking().getTrip() != null && ticket.getBooking().getTrip().getRoute() != null ? ticket.getBooking().getTrip().getRoute().getDestination() : null)
                .departureTime(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getDepartureTime() : null)
                .arrivalTime(ticket.getBooking() != null && ticket.getBooking().getTrip() != null ? ticket.getBooking().getTrip().getArrivalTime() : null)
                .issuedAt(ticket.getIssuedAt())
                .build();
    }
}
