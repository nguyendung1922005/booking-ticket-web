package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentTransactionRepository paymentRepo;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TripSeatRepository tripSeatRepository;
    private final BookingExpirationHelper bookingExpirationHelper;

    @Override
    @Transactional(noRollbackFor = ConflictException.class)
    public PaymentTransactionResponse processPayment(Long userId, boolean isAdmin, PaymentRequest request) {
        if (request == null || request.getBookingId() == null
                || !StringUtils.hasText(request.getIdempotencyKey())
                || request.getPaymentMethod() == null) {
            throw new BadRequestException("Thiếu bookingId, phương thức thanh toán hoặc Idempotency-Key");
        }

        String idempotencyKey = request.getIdempotencyKey().trim();
        if (idempotencyKey.length() > 64) {
            throw new BadRequestException("Idempotency-Key không được vượt quá 64 ký tự");
        }

        // Khóa Booking TRƯỚC bất kỳ non-locking SELECT nào để tránh MVCC snapshot cũ trong REPEATABLE READ
        Booking booking = bookingRepository.findByIdForUpdate(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));

        boolean isOwner = booking.getUser().getId().equals(userId);
        if (!isOwner && (!isAdmin || request.getPaymentMethod() != PaymentMethod.MANUAL)) {
            throw new AccessDeniedException("Bạn không có quyền thanh toán đơn đặt vé này");
        }

        // Kiểm tra Idempotency-Key bằng locking read (FOR UPDATE) để luôn đọc bản ghi đã commit mới nhất
        Optional<PaymentTransaction> existing = paymentRepo.findByIdempotencyKeyForUpdate(idempotencyKey);
        if (existing.isPresent()) {
            PaymentTransaction tx = existing.get();
            if (!tx.getBooking().getId().equals(booking.getId())) {
                throw new ConflictException("Idempotency-Key đã được sử dụng cho một đơn đặt vé khác");
            }
            if (tx.getStatus() == PaymentStatus.PENDING) {
                throw new ConflictException("Giao dịch thanh toán đang được xử lý");
            }
            return toResponse(tx);
        }

        if (booking.getStatus() == BookingStatus.PAID || booking.getStatus() == BookingStatus.PROCESSING) {
            throw new ConflictException("Đơn đặt vé đã được thanh toán hoặc đang xử lý");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            throw new ConflictException("Đơn đặt vé đã bị hủy hoặc hết hạn");
        }
        if (booking.getTrip().getStatus() != TripStatus.SCHEDULED) {
            throw new ConflictException("Chuyến đi đã khởi hành hoặc bị hủy, không thể thanh toán");
        }

        List<Ticket> activeTickets = ticketRepository.findByBookingIdWithTripSeat(booking.getId()).stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE && t.getTripSeat() != null)
                .toList();
        if (activeTickets.isEmpty()) {
            throw new ConflictException("Đơn đặt vé không còn vé hợp lệ để thanh toán");
        }

        List<Long> seatIdsToLock = activeTickets.stream()
                .map(t -> t.getTripSeat().getId())
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        List<TripSeat> lockedSeats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(seatIdsToLock);
        if (lockedSeats.size() != seatIdsToLock.size()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin ghế của đơn đặt vé");
        }

        LocalDateTime now = LocalDateTime.now();
        boolean bookingExpired = booking.getExpiresAt() != null && booking.getExpiresAt().isBefore(now);
        boolean anySeatExpired = lockedSeats.stream().anyMatch(ts ->
                ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedUntil() != null
                        && ts.getLockedUntil().isBefore(now));

        if (bookingExpired || anySeatExpired) {
            bookingExpirationHelper.releaseTicketsAndSeats(booking, BookingStatus.EXPIRED);
            List<Long> expiredSeatIds = lockedSeats.stream().map(TripSeat::getId).toList();
            List<String> expiredSeatNums = lockedSeats.stream().map(ts -> ts.getSeat().getSeatNumber()).toList();
            throw new ConflictException(
                    "Đơn đặt vé đã hết hạn giữ ghế (10 phút). Ghế đã được giải phóng, vui lòng chọn lại ghế.",
                    expiredSeatIds,
                    expiredSeatNums
            );
        }

        List<Long> conflictSeatIds = new ArrayList<>();
        List<String> conflictSeatNums = new ArrayList<>();
        for (TripSeat ts : lockedSeats) {
            boolean heldByBookingOwner = ts.getStatus() == TripSeatStatus.HOLDING
                    && (ts.getLockedByUser() == null
                    || ts.getLockedByUser().getId().equals(booking.getUser().getId()));
            // Tương thích ngược với đơn PENDING cũ trước refactor (ghế đang BOOKED gắn với ACTIVE ticket của chính booking này)
            boolean legacyBookedForThisBooking = ts.getStatus() == TripSeatStatus.BOOKED;
            if (!heldByBookingOwner && !legacyBookedForThisBooking) {
                conflictSeatIds.add(ts.getId());
                conflictSeatNums.add(ts.getSeat().getSeatNumber());
            }
        }
        if (!conflictSeatIds.isEmpty()) {
            throw new ConflictException(
                    "Ghế " + String.join(", ", conflictSeatNums)
                            + " không còn hợp lệ để thanh toán. Vui lòng kiểm tra lại sơ đồ ghế.",
                    conflictSeatIds,
                    conflictSeatNums
            );
        }

        // Chuyển PROCESSING trước khi ghi giao dịch thanh toán PENDING -> SUCCESS
        booking.setStatus(BookingStatus.PROCESSING);
        bookingRepository.saveAndFlush(booking);

        String txRef = "TX" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        PaymentTransaction tx = PaymentTransaction.builder()
                .booking(booking)
                .idempotencyKey(idempotencyKey)
                .transactionRef(txRef)
                .amount(booking.getTotalAmount())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.PENDING)
                .build();
        paymentRepo.saveAndFlush(tx);

        tx.setStatus(PaymentStatus.SUCCESS);
        tx.setPaidAt(now);
        paymentRepo.save(tx);

        for (TripSeat ts : lockedSeats) {
            ts.setStatus(TripSeatStatus.BOOKED);
            ts.setLockedByUser(null);
            ts.setLockedUntil(null);
        }
        tripSeatRepository.saveAll(lockedSeats);

        booking.setStatus(BookingStatus.PAID);
        bookingRepository.save(booking);

        return toResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentTransactionResponse getByIdempotencyKey(String key, Long userId, boolean isAdmin) {
        PaymentTransaction tx = paymentRepo.findByIdempotencyKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch"));
        if (!isAdmin && !tx.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem giao dịch này");
        }
        return toResponse(tx);
    }

    private PaymentTransactionResponse toResponse(PaymentTransaction tx) {
        return PaymentTransactionResponse.builder()
                .id(tx.getId())
                .bookingId(tx.getBooking().getId())
                .bookingCode(tx.getBooking().getBookingCode())
                .idempotencyKey(tx.getIdempotencyKey())
                .transactionRef(tx.getTransactionRef())
                .amount(tx.getAmount())
                .paymentMethod(tx.getPaymentMethod())
                .status(tx.getStatus())
                .paidAt(tx.getPaidAt())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
