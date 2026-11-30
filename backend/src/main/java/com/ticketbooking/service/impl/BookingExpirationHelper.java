package com.ticketbooking.service.impl;

import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class BookingExpirationHelper {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TripSeatRepository tripSeatRepository;
    private final PlatformTransactionManager transactionManager;

    /**
     * Khóa và chuyển trạng thái một đơn PENDING đã hết hạn sang EXPIRED trong transaction REQUIRES_NEW độc lập.
     * Dùng TransactionTemplate trực tiếp để an toàn kể cả khi được gọi nội bộ từ class này.
     */
    public boolean expireBookingIfExpired(Long bookingId) {
        if (bookingId == null) {
            return false;
        }
        TransactionTemplate requiresNewTx = new TransactionTemplate(transactionManager);
        requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Boolean expired = requiresNewTx.execute(status -> {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
            if (booking == null || booking.getStatus() != BookingStatus.PENDING) {
                return false;
            }
            LocalDateTime now = LocalDateTime.now();
            if (booking.getExpiresAt() == null || !booking.getExpiresAt().isBefore(now)) {
                return false;
            }
            releaseTicketsAndSeats(booking, BookingStatus.EXPIRED);
            return true;
        });
        return Boolean.TRUE.equals(expired);
    }

    /**
     * Hết hạn toàn bộ các đơn PENDING quá hạn đang giữ danh sách tripSeatIds.
     * Chỉ gọi TRƯỚC khi khóa TripSeat để đảm bảo thứ tự khóa chuẩn Booking -> TripSeat.
     */
    public void expireStaleBookingsForTripSeats(List<Long> tripSeatIds) {
        if (tripSeatIds == null || tripSeatIds.isEmpty()) {
            return;
        }
        List<Long> bookingIds = ticketRepository.findActiveBookingIdsByTripSeatIds(tripSeatIds);
        for (Long bookingId : bookingIds) {
            expireBookingIfExpired(bookingId);
        }
    }

    /**
     * Hủy các vé ACTIVE của booking và giải phóng TripSeat về AVAILABLE.
     * Caller PHẢI đang giữ khóa PESSIMISTIC_WRITE trên Booking.
     */
    public void releaseTicketsAndSeats(Booking booking, BookingStatus targetStatus) {
        List<Ticket> tickets = ticketRepository.findByBookingIdWithTripSeat(booking.getId());
        List<Long> seatIdsToLock = tickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE && t.getTripSeat() != null)
                .map(t -> t.getTripSeat().getId())
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        Map<Long, TripSeat> lockedSeats = seatIdsToLock.isEmpty()
                ? Map.of()
                : tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(seatIdsToLock)
                        .stream()
                        .collect(Collectors.toMap(TripSeat::getId, Function.identity()));

        for (Ticket ticket : tickets) {
            if (ticket.getStatus() == TicketStatus.ACTIVE) {
                ticket.setStatus(TicketStatus.CANCELLED);
                TripSeat ts = ticket.getTripSeat() != null
                        ? lockedSeats.get(ticket.getTripSeat().getId())
                        : null;
                if (ts != null) {
                    ts.setStatus(TripSeatStatus.AVAILABLE);
                    ts.setLockedByUser(null);
                    ts.setLockedUntil(null);
                }
            }
        }

        if (!lockedSeats.isEmpty()) {
            tripSeatRepository.saveAll(lockedSeats.values());
        }
        if (!tickets.isEmpty()) {
            ticketRepository.saveAll(tickets);
        }
        booking.setStatus(targetStatus);
        bookingRepository.save(booking);
    }
}
