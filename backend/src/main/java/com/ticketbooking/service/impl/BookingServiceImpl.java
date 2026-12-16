package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.BookingStatusResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.UnauthorizedException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.User;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.repository.UserRepository;
import com.ticketbooking.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private static final int DEFAULT_HOLD_MINUTES = 10;

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TicketRepository ticketRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BookingExpirationHelper bookingExpirationHelper;
    private final TransactionTemplate transactionTemplate;
    private final LockRetryExecutor lockRetryExecutor;

    @Override
    public BookingResponse createBooking(Long userId, BookingRequest request) {
        if (request == null || request.getTripId() == null || request.getTripSeatIds() == null
                || request.getTripSeatIds().isEmpty() || request.getPassengers() == null
                || request.getPassengers().isEmpty()) {
            throw new BadRequestException("Thông tin đặt vé và hành khách không hợp lệ");
        }

        List<Long> sortedSeatIds = request.getTripSeatIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (sortedSeatIds.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn ít nhất một ghế");
        }

        Map<Long, BookingRequest.PassengerInfo> passengerBySeatId = validateAndMapPassengers(
                request.getPassengers(), sortedSeatIds);

        // Hết hạn các đơn PENDING quá hạn TRƯỚC khi khóa TripSeat để đảm bảo thứ tự khóa chuẩn Booking -> TripSeat
        bookingExpirationHelper.expireStaleBookingsForTripSeats(sortedSeatIds);

        return lockRetryExecutor.execute("createBooking", () -> transactionTemplate.execute(status -> {
            // Khóa bi quan theo thứ tự ID tăng dần để tránh deadlock & double-booking.
            // PHẢI là câu lệnh đầu tiên của transaction: với MySQL REPEATABLE READ, snapshot được tạo ở SELECT
            // thường đầu tiên. Nếu đọc User/Trip trước, request "Đặt vé" gửi trùng (double-click) sẽ chờ khóa xong
            // rồi vẫn đọc snapshot cũ ở bước kiểm tra vé ACTIVE -> tạo 2 đơn PENDING cho cùng một ghế.
            List<TripSeat> tripSeats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(sortedSeatIds);
            if (tripSeats.size() != sortedSeatIds.size()) {
                throw new ResourceNotFoundException("Một hoặc nhiều ghế không tồn tại");
            }

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
            }

            Trip trip = tripRepository.findById(request.getTripId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));
            if (trip.getStatus() != TripStatus.SCHEDULED) {
                throw new ConflictException("Chuyến đi đã khởi hành hoặc bị hủy, không thể đặt vé");
            }

            LocalDateTime now = LocalDateTime.now();
            List<Long> conflictIds = new ArrayList<>();
            List<String> conflictNumbers = new ArrayList<>();

            for (TripSeat ts : tripSeats) {
                if (!ts.getTrip().getId().equals(trip.getId())) {
                    throw new BadRequestException("Ghế " + ts.getSeat().getSeatNumber() + " không thuộc chuyến đi này");
                }
                boolean isValidHold = ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedByUser() != null
                        && ts.getLockedByUser().getId().equals(userId)
                        && (ts.getLockedUntil() == null || !ts.getLockedUntil().isBefore(now));
                if (!isValidHold) {
                    conflictIds.add(ts.getId());
                    conflictNumbers.add(ts.getSeat().getSeatNumber());
                }
            }

            if (!conflictIds.isEmpty()) {
                throw new ConflictException(
                        "Ghế " + String.join(", ", conflictNumbers) + " chưa được giữ hoặc đã hết thời gian giữ ghế (10 phút)",
                        conflictIds,
                        conflictNumbers
                );
            }

            // Chặn tuyệt đối trường hợp ghế đã nằm trong một đơn PENDING/PROCESSING/PAID khác chưa hoàn tất
            List<Ticket> existingActiveTickets = ticketRepository.findActiveByTripSeatIdsWithDetails(sortedSeatIds);
            if (!existingActiveTickets.isEmpty()) {
                List<Long> activeConflictIds = existingActiveTickets.stream()
                        .map(t -> t.getTripSeat().getId())
                        .distinct()
                        .toList();
                List<String> activeConflictNums = existingActiveTickets.stream()
                        .map(t -> t.getTripSeat().getSeat().getSeatNumber())
                        .distinct()
                        .toList();
                throw new ConflictException(
                        "Ghế " + String.join(", ", activeConflictNums)
                                + " đã có vé hoạt động hoặc đang nằm trong đơn chờ thanh toán khác.",
                        activeConflictIds,
                        activeConflictNums
                );
            }

            LocalDateTime bookingExpiresAt = tripSeats.stream()
                    .map(TripSeat::getLockedUntil)
                    .filter(Objects::nonNull)
                    .min(LocalDateTime::compareTo)
                    .orElse(now.plusMinutes(DEFAULT_HOLD_MINUTES));

            // Tính tổng tiền từ giá thực tế trong DB (tuyệt đối không tin giá từ client)
            BigDecimal total = BigDecimal.ZERO;
            for (TripSeat ts : tripSeats) {
                BigDecimal extra = ts.getSeat().getExtraPrice() != null ? ts.getSeat().getExtraPrice() : BigDecimal.ZERO;
                BigDecimal seatPrice = trip.getBasePrice().add(extra);
                ts.setFinalPrice(seatPrice);
                // Giữ trạng thái HOLDING cho đến khi thanh toán SUCCESS mới chuyển sang BOOKED
                ts.setStatus(TripSeatStatus.HOLDING);
                ts.setLockedByUser(user);
                ts.setLockedUntil(bookingExpiresAt);
                total = total.add(seatPrice);
            }
            tripSeatRepository.saveAll(tripSeats);

            String bookingCode = "BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
            Booking booking = Booking.builder()
                    .bookingCode(bookingCode)
                    .user(user)
                    .trip(trip)
                    .totalAmount(total)
                    .status(BookingStatus.PENDING)
                    .expiresAt(bookingExpiresAt)
                    .build();
            bookingRepository.save(booking);

            List<Ticket> ticketsToSave = new ArrayList<>();
            for (TripSeat ts : tripSeats) {
                BookingRequest.PassengerInfo p = passengerBySeatId.get(ts.getId());
                String ticketCode = "TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
                ticketsToSave.add(Ticket.builder()
                        .ticketCode(ticketCode)
                        .booking(booking)
                        .tripSeat(ts)
                        .passengerName(p.getPassengerName().trim())
                        .passengerPhone(p.getPassengerPhone() != null ? p.getPassengerPhone().trim() : null)
                        .passengerIdCard(p.getPassengerIdCard() != null ? p.getPassengerIdCard().trim() : null)
                        .price(ts.getFinalPrice())
                        .status(TicketStatus.ACTIVE)
                        .build());
            }
            // flush trong transaction để vi phạm uk_tickets_active_trip_seat (nếu có) nổ ra tại đây, không phải lúc commit
            List<Ticket> savedTickets = ticketRepository.saveAllAndFlush(ticketsToSave);
            return toResponse(booking, savedTickets);
        }));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id, Long userId, boolean isAdmin) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        assertOwnerOrAdmin(b, userId, isAdmin);
        return toResponse(b, ticketRepository.findByBookingIdWithTripSeat(b.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingByCode(String code, Long userId, boolean isAdmin) {
        Booking b = bookingRepository.findByBookingCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        assertOwnerOrAdmin(b, userId, isAdmin);
        return toResponse(b, ticketRepository.findByBookingIdWithTripSeat(b.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingStatusResponse getBookingStatusByCode(String code, Long userId, boolean isAdmin) {
        Booking b = bookingRepository.findByBookingCodeIgnoreCase(code == null ? "" : code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        assertOwnerOrAdmin(b, userId, isAdmin);
        var tx = paymentTransactionRepository
                .findFirstByBookingIdAndStatusOrderByPaidAtDesc(b.getId(), PaymentStatus.SUCCESS)
                .orElse(null);
        return BookingStatusResponse.builder()
                .bookingId(b.getId())
                .bookingCode(b.getBookingCode())
                .status(b.getStatus())
                .totalAmount(b.getTotalAmount())
                .expiresAt(b.getExpiresAt())
                .serverTime(LocalDateTime.now())
                .note(b.getNote())
                .transactionRef(tx != null ? tx.getTransactionRef() : null)
                .paidAt(tx != null ? tx.getPaidAt() : null)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByUser(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(b -> toResponse(b, ticketRepository.findByBookingIdWithTripSeat(b.getId())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings(BookingStatus status) {
        List<Booking> bookings = status != null
                ? bookingRepository.findByStatusWithDetailsOrderByCreatedAtDesc(status)
                : bookingRepository.findAllWithDetailsOrderByCreatedAtDesc();
        return bookings.stream()
                .map(b -> toResponse(b, ticketRepository.findByBookingIdWithTripSeat(b.getId())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void cancelBooking(Long id, Long userId, boolean isAdmin) {
        Booking b = bookingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));
        assertOwnerOrAdmin(b, userId, isAdmin);

        if (b.getStatus() == BookingStatus.CANCELLED || b.getStatus() == BookingStatus.EXPIRED) {
            throw new ConflictException("Đơn đặt vé đã bị hủy hoặc đã hết hạn trước đó");
        }
        if (b.getStatus() == BookingStatus.PROCESSING) {
            throw new ConflictException("Đơn đặt vé đang trong quá trình thanh toán, vui lòng thử lại sau giây lát");
        }
        if (b.getStatus() == BookingStatus.REFUND_NEEDED) {
            throw new ConflictException("Đơn đặt vé đang chờ hoàn tiền, không thể hủy");
        }
        if (b.getTrip().getStatus() == TripStatus.DEPARTED) {
            throw new ConflictException("Chuyến đi đã khởi hành, không thể hủy đơn đặt vé");
        }

        bookingExpirationHelper.releaseTicketsAndSeats(b, BookingStatus.CANCELLED);
    }

    private void assertOwnerOrAdmin(Booking booking, Long userId, boolean isAdmin) {
        if (!isAdmin && !booking.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền thao tác với đơn đặt vé này");
        }
    }

    private Map<Long, BookingRequest.PassengerInfo> validateAndMapPassengers(
            List<BookingRequest.PassengerInfo> passengers,
            List<Long> sortedSeatIds) {
        if (passengers.size() != sortedSeatIds.size()) {
            throw new BadRequestException("Số lượng thông tin hành khách phải khớp với số ghế đã chọn");
        }
        Map<Long, BookingRequest.PassengerInfo> passengerBySeatId = new LinkedHashMap<>();
        for (BookingRequest.PassengerInfo p : passengers) {
            if (p == null || p.getTripSeatId() == null) {
                throw new BadRequestException("Thiếu mã ghế cho hành khách");
            }
            if (p.getPassengerName() == null || p.getPassengerName().isBlank()) {
                throw new BadRequestException("Họ tên hành khách không được để trống");
            }
            if (passengerBySeatId.putIfAbsent(p.getTripSeatId(), p) != null) {
                throw new BadRequestException("Thông tin hành khách bị trùng lặp cho cùng một ghế");
            }
        }
        if (!passengerBySeatId.keySet().containsAll(sortedSeatIds)) {
            throw new BadRequestException("Danh sách hành khách không khớp với các ghế đã chọn");
        }
        return passengerBySeatId;
    }

    private BookingResponse toResponse(Booking b, List<Ticket> tickets) {
        List<TicketResponse> ticketResponses = tickets.stream().map(t -> TicketResponse.builder()
                .id(t.getId())
                .ticketCode(t.getTicketCode())
                .bookingId(b.getId())
                .bookingCode(b.getBookingCode())
                .bookingStatus(b.getStatus())
                .tripId(b.getTrip().getId())
                .tripStatus(b.getTrip().getStatus())
                .seatNumber(t.getTripSeat().getSeat().getSeatNumber())
                .seatType(t.getTripSeat().getSeat().getSeatType().name())
                .passengerName(t.getPassengerName())
                .passengerPhone(t.getPassengerPhone())
                .passengerIdCard(t.getPassengerIdCard())
                .price(t.getPrice())
                .status(t.getStatus())
                .origin(b.getTrip().getRoute().getOrigin())
                .destination(b.getTrip().getRoute().getDestination())
                .departureTime(b.getTrip().getDepartureTime().toString())
                .arrivalTime(b.getTrip().getArrivalTime() != null ? b.getTrip().getArrivalTime().toString() : null)
                .vehicleName(b.getTrip().getVehicle().getName())
                .vehicleCode(b.getTrip().getVehicle().getCode())
                .vehicleType(b.getTrip().getVehicle().getType())
                .build()).collect(Collectors.toList());

        return BookingResponse.builder()
                .id(b.getId())
                .bookingCode(b.getBookingCode())
                .tripId(b.getTrip().getId())
                .origin(b.getTrip().getRoute().getOrigin())
                .destination(b.getTrip().getRoute().getDestination())
                .departureTime(b.getTrip().getDepartureTime())
                .totalAmount(b.getTotalAmount())
                .status(b.getStatus())
                .note(b.getNote())
                .expiresAt(b.getExpiresAt())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .tickets(ticketResponses)
                .build();
    }
}
